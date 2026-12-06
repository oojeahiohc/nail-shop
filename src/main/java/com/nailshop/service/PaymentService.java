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

@Service
public class PaymentService {

    private final PaymentMapper paymentMapper;
    private final ReservationMapper reservationMapper;
    private final MembershipMapper membershipMapper;
    private final CustomerMapper customerMapper;

    public PaymentService(PaymentMapper paymentMapper,
            ReservationMapper reservationMapper, MembershipMapper membershipMapper,
            CustomerMapper customerMapper) {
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
        if (page < 1) throw invalid("페이지는 1 이상이어야 합니다.");

        if (customerId != null && customerMapper.findById(customerId) == null) {
            throw new ApiException(404, "NOT_FOUND", "고객이 없습니다.");
        }
        if (reservationId != null && reservationMapper.findById(reservationId) == null) {
            throw new ApiException(404, "NOT_FOUND", "예약이 없습니다.");
        }

        long count = paymentMapper.count(customerId, reservationId);
        long offset = (page - 1L) * Page.SIZE;
        List<PaymentDetail> items = offset >= count ? List.of()
                : paymentMapper.findPage(customerId, reservationId, Page.SIZE, offset)
                    .stream().map(this::detail).toList();

        return Page.of(items, page, count);
    }

    // 결제 기록, 스냅샷, 회원권 차감 및 예약 완료를 함께 커밋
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

        // 최초 결제만 허용, 취소 및 재결제는 별도 구현
        if (!"BOOKED".equals(reservation.status())
                || !"UNPAID".equals(reservation.paymentStatus()) || previous != null) {
            throw new ApiException(409, "INVALID_STATE", "결제할 수 없는 예약 상태입니다.");
        }

        var actual = reservationMapper.findItems(reservationId, "ACTUAL").stream()
                .sorted(Comparator.comparing(ReservationItem::id)).toList();

        String currentToken = TreatmentToken.create(reservationId, actual, null, null, 0L);
        if (!currentToken.equals(request.expectedTreatmentToken())) {
            throw new ApiException(409, "PAYMENT_DATA_CHANGED",
                    "실제 시술 정보가 변경되었습니다. 최신 금액을 확인해 주세요.");
        }
        if (actual.isEmpty()) throw invalid("실제 시술을 먼저 저장해 주세요.");

        long subtotal = sum(actual.stream().map(ReservationItem::price).toList());
        long discount = request.discountAmount();

        if (discount < 0 || discount > subtotal) {
            throw invalid("할인액은 시술 합계 이하여야 합니다.");
        }

        long total = subtotal - discount;
        var methodCodes = new HashSet<String>();

        for (var method : request.methods()) {
            if (!List.of("CASH", "CARD", "TRANSFER", "MEMBERSHIP").contains(method.method())
                    || method.amount() <= 0 || !methodCodes.add(method.method())) {
                throw invalid("결제 수단 및 금액을 확인해 주세요.");
            }
        }

        if (sum(request.methods().stream().map(MethodAmount::amount).toList()) != total) {
            throw invalid("결제 수단별 금액 합계가 최종 결제액과 다릅니다.");
        }

        long membershipAmount = request.methods().stream()
                .filter(m -> "MEMBERSHIP".equals(m.method()))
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
            throw new ApiException(409, "INSUFFICIENT_BALANCE",
                    "사용 가능한 회원권 잔액이 부족합니다.");
        }

        List<Long> prices = actual.stream().map(ReservationItem::price).toList();
        List<Long> discounts = PaymentAllocation.allocate(prices, discount);
        var net = new ArrayList<Long>();

        for (int i = 0; i < actual.size(); i++) {
            net.add(prices.get(i) - discounts.get(i));
        }

        List<Long> shares = PaymentAllocation.allocate(net, membershipAmount);

        // 예약별 순번 1, 최초 결제의 기존 차감 유지액 0원
        try {
            paymentMapper.insert(reservationId, 1, subtotal, discount,
                    total, 0L, paidAt, userId, requestKey);
        } catch (DuplicateKeyException e) {
            throw duplicate();
        }

        long paymentId = paymentMapper.lastInsertId();

        for (var method : request.methods()) {
            paymentMapper.insertMethod(paymentId, method.method(), method.amount());
        }

        for (int i = 0; i < actual.size(); i++) {
            var item = actual.get(i);
            paymentMapper.insertItem(paymentId, item.serviceId(), item.serviceName(),
                    item.price(), discounts.get(i), shares.get(i));
        }

        // 만료일이 가까운 구매 건부터 실제 차감 및 사용 이력 생성
        long remainingToUse = membershipAmount;

        for (var purchase : usable) {
            if (remainingToUse == 0) break;

            long used = Math.min(remainingToUse, purchase.remainingAmount());
            long remaining = purchase.remainingAmount() - used;

            if (membershipMapper.deduct(purchase.id(), remaining,
                    remaining == 0 ? "EXHAUSTED" : "ACTIVE") != 1) {
                throw new ApiException(409, "INVALID_STATE", "회원권 상태가 변경되었습니다.");
            }

            membershipMapper.insertUsage(purchase.id(), paymentId, used, paidAt);
            remainingToUse -= used;
        }

        if (remainingToUse != 0 || reservationMapper.completePayment(reservationId, paidAt) != 1) {
            throw new ApiException(409, "INVALID_STATE", "결제 상태를 확인해 주세요.");
        }

        var saved = detail(paymentMapper.findById(paymentId));
        long balance = customerMapper.findById(reservation.customerId()).availableBalance();

        return new PaymentResult(saved, "COMPLETED", "PAID", balance);
    }

    private long sum(List<Long> values) {
        try {
            long total = 0;
            for (long value : values) total = Math.addExact(total, value);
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