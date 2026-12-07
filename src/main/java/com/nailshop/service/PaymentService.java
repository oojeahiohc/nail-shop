package com.nailshop.service;

import com.nailshop.domain.Payment;
import com.nailshop.domain.ReservationItem;
import com.nailshop.dto.common.Page;
import com.nailshop.dto.membership.MembershipPurchase;
import com.nailshop.dto.payment.MethodAmount;
import com.nailshop.dto.payment.PaymentDetail;
import com.nailshop.dto.payment.PaymentRequest;
import com.nailshop.dto.payment.PaymentResult;
import com.nailshop.exception.ApiException;
import com.nailshop.mapper.CustomerMapper;
import com.nailshop.mapper.MembershipMapper;
import com.nailshop.mapper.PaymentMapper;
import com.nailshop.mapper.ReservationMapper;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import com.nailshop.dto.payment.PaymentCancelRequest;
import com.nailshop.dto.payment.PaymentCancelResult;

@Service
public class PaymentService {

	private final PaymentMapper paymentMapper;
	private final ReservationMapper reservationMapper;
	private final MembershipMapper membershipMapper;
	private final CustomerMapper customerMapper;

	public PaymentService(PaymentMapper paymentMapper, ReservationMapper reservationMapper,
			MembershipMapper membershipMapper, CustomerMapper customerMapper) {
		this.paymentMapper = paymentMapper;
		this.reservationMapper = reservationMapper;
		this.membershipMapper = membershipMapper;
		this.customerMapper = customerMapper;
	}

	// 예약 상세에서도 동일한 결제 스냅샷 조회 규칙 사용
	public PaymentDetail latest(Long reservationId) {
		var payment = paymentMapper.findLatest(reservationId);
		return payment == null ? null : detail(payment);
	}

	private PaymentDetail detail(Payment payment) {
		return PaymentDetail.of(payment, paymentMapper.findMethods(payment.id()),
				paymentMapper.findItems(payment.id()));
	}

	@Transactional(readOnly = true)
	public Page<PaymentDetail> getPayments(Long customerId, Long reservationId, int page) {
		if (page < 1)
			throw invalid("페이지는 1 이상이어야 합니다.");

		if (customerId != null && customerMapper.findById(customerId) == null) {
			throw new ApiException(404, "NOT_FOUND", "고객이 없습니다.");
		}
		if (reservationId != null && reservationMapper.findById(reservationId) == null) {
			throw new ApiException(404, "NOT_FOUND", "예약이 없습니다.");
		}

		long count = paymentMapper.count(customerId, reservationId);
		long offset = (page - 1L) * Page.SIZE;
		List<PaymentDetail> items = offset >= count ? List.of()
				: paymentMapper.findPage(customerId, reservationId, Page.SIZE, offset).stream().map(this::detail)
						.toList();

		return Page.of(items, page, count);
	}

	// 실제 수납액 전체 취소, 회원권 차감 및 최초 방문 기록 유지
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public PaymentCancelResult cancel(Long paymentId, PaymentCancelRequest request, Long userId) {
		Long reservationId = paymentMapper.findReservationId(paymentId);

		if (reservationId == null) {
			throw new ApiException(404, "NOT_FOUND", "결제 기록이 없습니다.");
		}

		// 결제, 취소, 실제 시술 수정이 동일 예약 행을 잠그도록 통일
		if (reservationMapper.lockReservation(reservationId) == null) {
			throw new ApiException(404, "NOT_FOUND", "예약이 없습니다.");
		}

		// 잠금 획득 후 최신 결제 및 예약 상태 확인
		var reservation = reservationMapper.findById(reservationId);
		var current = latest(reservationId);

		if (current == null || !current.id().equals(paymentId) || !"PAID".equals(current.status())
				|| !"COMPLETED".equals(reservation.status()) || !"PAID".equals(reservation.paymentStatus())) {
			throw new ApiException(409, "INVALID_STATE", "최신 결제 완료 건만 취소할 수 있습니다.");
		}

		long received = current.receivedAmount();

		if (received <= 0) {
			throw new ApiException(409, "INVALID_STATE", "실제 수납 금액이 없는 결제는 취소할 수 없습니다.");
		}

		LocalDateTime cancelledAt = now();

		// 취소 정보와 예약 결제 상태를 하나의 트랜잭션으로 저장
		if (paymentMapper.cancel(paymentId, request.cancelReason().strip(), cancelledAt, userId) != 1
				|| reservationMapper.markPaymentRefunded(reservationId) != 1) {
			throw new ApiException(409, "INVALID_STATE", "결제 상태가 변경되었습니다.");
		}

		var saved = detail(paymentMapper.findById(paymentId));

		return new PaymentCancelResult(saved, "COMPLETED", "REFUNDED", received);
	}

	// 최초 결제와 재결제의 기록, 회원권 차감 및 예약 상태를 함께 저장
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public PaymentResult register(Long reservationId, PaymentRequest request, Long userId) {
		if (reservationMapper.lockReservation(reservationId) == null) {
			throw new ApiException(404, "NOT_FOUND", "예약이 없습니다.");
		}

		String requestKey = request.requestKey().toString();
		if (paymentMapper.findByRequestKey(requestKey) != null) {
			throw duplicate();
		}

		var reservation = reservationMapper.findById(reservationId);
		var previous = latest(reservationId);

		// 최초 결제 또는 최신 결제가 취소된 예약만 결제 허용
		boolean first = "BOOKED".equals(reservation.status()) && "UNPAID".equals(reservation.paymentStatus())
				&& previous == null;

		boolean repayment = "COMPLETED".equals(reservation.status()) && "REFUNDED".equals(reservation.paymentStatus())
				&& previous != null && "REFUNDED".equals(previous.status());

		if (!first && !repayment) {
			throw new ApiException(409, "INVALID_STATE", "결제할 수 없는 예약 상태입니다.");
		}

		// 이전 회차에서 누적된 회원권 차감액은 재결제에서도 유지
		long retained = repayment ? previous.membershipAmount() : 0L;

		int attemptNo;
		try {
			attemptNo = first ? 1 : Math.incrementExact(previous.attemptNo());
		} catch (ArithmeticException e) {
			throw invalid("결제 회차가 허용 범위를 초과했습니다.");
		}

		var actual = reservationMapper.findItems(reservationId, "ACTUAL").stream()
				.sorted(Comparator.comparing(ReservationItem::id)).toList();

		String currentToken = TreatmentToken.create(reservationId, actual, previous == null ? null : previous.id(),
				previous == null ? null : previous.status(), retained);
		if (!currentToken.equals(request.expectedTreatmentToken())) {
			throw new ApiException(409, "PAYMENT_DATA_CHANGED", "실제 시술 또는 결제 정보가 변경되었습니다. 최신 금액을 확인해 주세요.");
		}
		if (actual.isEmpty())
			throw invalid("실제 시술을 먼저 저장해 주세요.");

		long subtotal = sum(actual.stream().map(ReservationItem::price).toList());
		long discount = request.discountAmount();

		if (discount < 0 || discount > subtotal) {
			throw invalid("할인액은 시술 합계 이하여야 합니다.");
		}

		long total = subtotal - discount;

		if (total < retained) {
			throw new ApiException(409, "INVALID_STATE", "최종 결제액은 기존 회원권 차감액보다 작을 수 없습니다.");
		}

		// 기존 차감액을 제외한 나머지 금액만 새로 결제
		long newAmount = total - retained;
		var methodCodes = new HashSet<String>();

		for (var method : request.methods()) {
			if (!List.of("CASH", "CARD", "TRANSFER", "MEMBERSHIP").contains(method.method()) || method.amount() <= 0
					|| !methodCodes.add(method.method())) {
				throw invalid("결제 수단 및 금액을 확인해 주세요.");
			}
		}

		if (sum(request.methods().stream().map(MethodAmount::amount).toList()) != newAmount) {
			throw invalid("결제 수단별 금액 합계가 신규 결제액과 다릅니다.");
		}

		long membershipAmount = request.methods().stream().filter(m -> "MEMBERSHIP".equals(m.method()))
				.mapToLong(MethodAmount::amount).findFirst().orElse(0L);

		// 다른 예약의 동시 회원권 결제와 자체 환불도 동일 구매 행 잠금으로 제어
		List<Long> locked = membershipAmount == 0 ? List.of()
				: membershipMapper.lockActivePurchases(reservation.customerId());

		// 잠금 대기 시간까지 반영하여 만료 기준 재검증
		LocalDateTime paidAt = now();
		var usable = new ArrayList<MembershipPurchase>();
		long needed = membershipAmount;

		for (Long purchaseId : locked) {
			var purchase = membershipMapper.findPurchaseById(purchaseId, paidAt);

			if ("ACTIVE".equals(purchase.status()) && purchase.expiresAt().isAfter(paidAt)
					&& purchase.remainingAmount() > 0) {
				usable.add(purchase);
				needed -= Math.min(needed, purchase.remainingAmount());
			}
		}

		if (needed > 0) {
			throw new ApiException(409, "INSUFFICIENT_BALANCE", "사용 가능한 회원권 잔액이 부족합니다.");
		}

		List<Long> prices = actual.stream().map(ReservationItem::price).toList();
		List<Long> discounts = PaymentAllocation.allocate(prices, discount);
		var net = new ArrayList<Long>();

		for (int i = 0; i < actual.size(); i++) {
			net.add(prices.get(i) - discounts.get(i));
		}

		// 시술별 회원권 배분액에는 기존 유지액과 이번 차감액 모두 포함
		List<Long> shares = PaymentAllocation.allocate(net, retained + membershipAmount);

		// 이전 결제는 그대로 두고 다음 회차의 새 결제 기록 생성
		try {
			paymentMapper.insert(reservationId, attemptNo, subtotal, discount, total, retained, paidAt, userId,
					requestKey);
		} catch (DuplicateKeyException e) {
			throw duplicate();
		}

		long paymentId = paymentMapper.lastInsertId();

		for (var method : request.methods()) {
			paymentMapper.insertMethod(paymentId, method.method(), method.amount());
		}

		for (int i = 0; i < actual.size(); i++) {
			var item = actual.get(i);
			paymentMapper.insertItem(paymentId, item.serviceId(), item.serviceName(), item.price(), discounts.get(i),
					shares.get(i));
		}

		// 만료일이 가까운 구매 건부터 실제 차감 및 사용 이력 생성
		long remainingToUse = membershipAmount;

		for (var purchase : usable) {
			if (remainingToUse == 0)
				break;

			long used = Math.min(remainingToUse, purchase.remainingAmount());
			long remaining = purchase.remainingAmount() - used;

			if (membershipMapper.deduct(purchase.id(), remaining, remaining == 0 ? "EXHAUSTED" : "ACTIVE") != 1) {
				throw new ApiException(409, "INVALID_STATE", "회원권 상태가 변경되었습니다.");
			}

			membershipMapper.insertUsage(purchase.id(), paymentId, used, paidAt);
			remainingToUse -= used;
		}

		if (remainingToUse != 0) {
			throw new ApiException(409, "INVALID_STATE", "회원권 차감액을 확인해 주세요.");
		}

		// 최초 결제에서만 방문 시각 기록, 재결제는 결제 상태만 변경
		int updated = first ? reservationMapper.completePayment(reservationId, paidAt)
				: reservationMapper.completeRepayment(reservationId);

		if (updated != 1) {
			throw new ApiException(409, "INVALID_STATE", "결제 상태를 확인해 주세요.");
		}

		var saved = detail(paymentMapper.findById(paymentId));
		long balance = customerMapper.findById(reservation.customerId()).availableBalance();

		return new PaymentResult(saved, "COMPLETED", "PAID", balance);
	}

	private long sum(List<Long> values) {
		try {
			long total = 0;
			for (long value : values)
				total = Math.addExact(total, value);
			return total;
		} catch (ArithmeticException e) {
			throw invalid("금액 합계가 허용 범위를 초과했습니다.");
		}
	}

	private ApiException invalid(String message) {
		return new ApiException(400, "INVALID_INPUT", message);
	}

	private ApiException duplicate() {
		return new ApiException(409, "DUPLICATE_REQUEST", "이미 처리된 결제 요청입니다.");
	}

	private LocalDateTime now() {
		return LocalDateTime.now(ZoneId.of("Asia/Seoul")).truncatedTo(ChronoUnit.MICROS);
	}
}