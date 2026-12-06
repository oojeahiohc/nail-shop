package com.nailshop.service;

import com.nailshop.domain.Reservation;
import com.nailshop.domain.ReservationItem;
import com.nailshop.dto.common.Page;
import com.nailshop.dto.customer.CustomerSummary;
import com.nailshop.dto.reservation.PlannedInput;
import com.nailshop.dto.reservation.ReservationCreateRequest;
import com.nailshop.dto.reservation.ReservationDetail;
import com.nailshop.dto.reservation.ReservationSummary;
import com.nailshop.dto.reservation.ReservationUpdateRequest;
import com.nailshop.exception.ApiException;
import com.nailshop.mapper.CustomerMapper;
import com.nailshop.mapper.ReservationMapper;
import com.nailshop.mapper.ServiceMapper;
import com.nailshop.mapper.UserMapper;
import java.time.DateTimeException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import com.nailshop.dto.reservation.ActualItemsRequest;
import com.nailshop.dto.reservation.Photo;
import com.nailshop.mapper.PhotoMapper;
import java.nio.charset.StandardCharsets;

@Service
public class ReservationService {

	private final ReservationMapper reservationMapper;
	private final CustomerMapper customerMapper;
	private final ServiceMapper serviceMapper;
	private final UserMapper userMapper;
	private final PhotoMapper photoMapper;
	private final PaymentService paymentService;

	public ReservationService(ReservationMapper reservationMapper, CustomerMapper customerMapper,
			ServiceMapper serviceMapper, UserMapper userMapper, PhotoMapper photoMapper,
			PaymentService paymentService) {
		this.reservationMapper = reservationMapper;
		this.customerMapper = customerMapper;
		this.serviceMapper = serviceMapper;
		this.userMapper = userMapper;
		this.photoMapper = photoMapper;
		this.paymentService = paymentService;
	}

	// 일정 조회, 종료 시각은 조회 구간에 포함하지 않음
	@Transactional(readOnly = true)
	public List<ReservationSummary> calendar(LocalDateTime start, LocalDateTime end, Long staffId) {
		validateDate(start);
		validateDate(end);

		if (!start.isBefore(end)) {
			throw new ApiException(400, "INVALID_INPUT", "조회 기간을 확인해 주세요.");
		}

		if (staffId != null && userMapper.findAccountById(staffId) == null) {
			throw new ApiException(404, "NOT_FOUND", "담당자가 없습니다.");
		}

		return reservationMapper.findCalendar(start, end, staffId).stream().map(this::summary).toList();
	}

	// 고객 이름, 정규화한 전화번호 및 고객 ID로 예약 이력 검색
	@Transactional(readOnly = true)
	public Page<ReservationSummary> search(String q, Long customerId, int page) {
		if (page < 1) {
			throw new ApiException(400, "INVALID_INPUT", "페이지는 1 이상이어야 합니다.");
		}

		if (customerId != null) {
			customer(customerId);
		}

		String keyword = q == null ? "" : q.strip();
		String phoneQuery = keyword.matches("[0-9()+\\s-]+") ? keyword.replaceAll("[^0-9]", "") : "";

		long count = reservationMapper.count(keyword, phoneQuery, customerId);
		long offset = (page - 1L) * Page.SIZE;

		List<ReservationSummary> items = offset >= count ? List.of()
				: reservationMapper.findPage(keyword, phoneQuery, customerId, Page.SIZE, offset).stream()
						.map(this::summary).toList();

		return Page.of(items, page, count);
	}

	// 고객 정보와 예정·실제 시술 상세 조회
	@Transactional(readOnly = true)
	public ReservationDetail detail(Long id) {
		return buildDetail(requireReservation(id));
	}

	// 예약 등록 (담당자 잠금, 중첩 검사, 예약 및 항목 저장을 단일 처리)
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public ReservationDetail create(ReservationCreateRequest request, Long userId) {
		validateDate(request.startAt());
		customer(request.customerId());

		// 동일 담당자의 모든 예약 등록 및 변경 요청을 직렬화
		lockStaff(request.staffId());

		var items = new ArrayList<ReservationItem>();
		for (Long serviceId : request.serviceIds()) {
			items.add(newPlanned(serviceId));
		}

		LocalDateTime start = request.startAt();
		LocalDateTime end = endAt(start, items);

		// 잠금 획득 후 다른 트랜잭션이 저장한 최신 예약 검사
		checkOverlap(request.staffId(), start, end, null);

		reservationMapper.insertReservation(request.customerId(), request.staffId(), userId, request.visitType(), start,
				end);

		// 예약 INSERT 직후 동일 DB 연결에서 자동 생성된 ID 조회
		long id = reservationMapper.lastInsertId();

		for (var item : items) {
			insertPlanned(id, item);
		}

		return buildDetail(requireReservation(id));
	} // 정상 종료 시 커밋, 실패 시 예약 및 예정 시술 전체 롤백

	// 일정 및 방문 유형 변경 (기존 예정 항목은 스냅샷 및 ID 유지)
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public ReservationDetail update(Long id, ReservationUpdateRequest request) {
		validateDate(request.startAt());

		// 같은 예약에 대한 동시 변경과 취소 방지
		Reservation current = lockReservation(id);
		requireBooked(current);

		// 기존 및 신규 담당자를 ID 오름차순으로 잠금
		if (current.staffId().equals(request.staffId())) {
			lockStaff(current.staffId());
		} else {
			lockStaff(Math.min(current.staffId(), request.staffId()));
			lockStaff(Math.max(current.staffId(), request.staffId()));
		}

		List<ReservationItem> oldItems = reservationMapper.findItems(id, "PLANNED");
		Map<Long, ReservationItem> oldById = oldItems.stream()
				.collect(Collectors.toMap(ReservationItem::id, item -> item));

		var retained = new HashSet<Long>();
		var items = new ArrayList<ReservationItem>();

		for (PlannedInput input : request.plannedItems()) {
			if (input.id() == null) {
				// 새로 추가하는 항목만 현재 시술 설정값 사용
				items.add(newPlanned(input.serviceId()));
			} else {
				var old = oldById.get(input.id());

				// 다른 예약의 항목, 서비스 변경 및 동일 항목 중복 전달 차단
				if (old == null || !old.serviceId().equals(input.serviceId()) || !retained.add(input.id())) {
					throw new ApiException(400, "INVALID_INPUT", "기존 예정 시술 항목을 확인해 주세요.");
				}

				items.add(old);
			}
		}

		LocalDateTime start = request.startAt();
		LocalDateTime end = endAt(start, items);
		checkOverlap(request.staffId(), start, end, id);

		reservationMapper.updateSchedule(id, request.staffId(), request.visitType(), start, end);

		// 제거 요청한 기존 항목만 삭제하고 새 항목만 INSERT
		for (var old : oldItems) {
			if (!retained.contains(old.id())) {
				reservationMapper.deletePlanned(id, old.id());
			}
		}

		for (var item : items) {
			if (item.id() == null) {
				insertPlanned(id, item);
			}
		}

		return buildDetail(requireReservation(id));
	} // 모든 변경이 성공한 경우에만 커밋

	// 예약 취소 및 노쇼 처리, 기존 시술과 일정 보존
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public ReservationSummary changeStatus(Long id, String status) {
		Reservation current = lockReservation(id);
		requireBooked(current);

		if ("NO_SHOW".equals(status) && !now().isAfter(current.startAt())) {
			throw new ApiException(409, "INVALID_STATE", "예약 시작 시각이 지난 후에만 노쇼 처리할 수 있습니다.");
		}

		if (!"CANCELLED".equals(status) && !"NO_SHOW".equals(status)) {
			throw new ApiException(400, "INVALID_INPUT", "예약 상태를 확인해 주세요.");
		}

		// 동일 담당자의 신규 예약 중첩 검사와 상태 변경을 직렬화
		lockStaff(current.staffId());
		reservationMapper.updateStatus(id, status);

		return summary(requireReservation(id));
	}

	// 예약 ID로 조회, 없는 예약은 404
	private Reservation requireReservation(Long id) {
		var result = reservationMapper.findById(id);
		if (result == null) {
			throw new ApiException(404, "NOT_FOUND", "예약이 없습니다.");
		}
		return result;
	}

	private Reservation lockReservation(Long id) {
		if (reservationMapper.lockReservation(id) == null) {
			throw new ApiException(404, "NOT_FOUND", "예약이 없습니다.");
		}
		return requireReservation(id);
	}

	private void lockStaff(Long id) {
		if (userMapper.lockStaff(id) == null) {
			throw new ApiException(404, "NOT_FOUND", "담당자가 없습니다.");
		}
	}

	private void requireBooked(Reservation reservation) {
		if (!"BOOKED".equals(reservation.status())) {
			throw new ApiException(409, "INVALID_STATE", "예약 상태인 경우에만 변경할 수 있습니다.");
		}
	}

	// 고객 정보 조회 중 회원권 잔액 변경 없음
	private CustomerSummary customer(Long id) {
		var found = customerMapper.findById(id);
		if (found == null) {
			throw new ApiException(404, "NOT_FOUND", "고객이 없습니다.");
		}

		return new CustomerSummary(found.id(), found.name(), found.phone(), found.hasMembership(),
				found.availableBalance(), found.lastVisitAt());
	}

	// 현재 시술 설정으로 신규 스냅샷 생성
	private ReservationItem newPlanned(Long serviceId) {
		var service = serviceMapper.findById(serviceId);

		if (service == null) {
			throw new ApiException(404, "NOT_FOUND", "시술 항목이 없습니다.");
		}

		return new ReservationItem(null, service.id(), "PLANNED", service.name(), service.price(),
				service.durationMinutes());
	}

	private void insertPlanned(Long reservationId, ReservationItem item) {
		reservationMapper.insertPlanned(reservationId, item.serviceId(), item.serviceName(), item.price(),
				item.durationMinutes());
	}

	// 예정 시술 소요 시간을 합산하여 종료 시각 계산
	private LocalDateTime endAt(LocalDateTime start, List<ReservationItem> items) {
		if (items.isEmpty()) {
			throw new ApiException(400, "INVALID_INPUT", "예정 시술을 선택해 주세요.");
		}

		try {
			long minutes = 0;
			for (var item : items) {
				minutes = Math.addExact(minutes, item.durationMinutes());
			}
			LocalDateTime end = start.plusMinutes(minutes);
			validateDate(end);
			if (!end.isAfter(start)) {
				throw new ApiException(400, "INVALID_INPUT", "예약 시간을 확인해 주세요.");
			}
			return end;
		} catch (ArithmeticException | DateTimeException e) {
			throw new ApiException(400, "INVALID_INPUT", "예약 시간을 확인해 주세요.");
		}
	}

	// MariaDB DATETIME(6) 저장 범위 및 정밀도 검증
	private void validateDate(LocalDateTime value) {
		if (value == null || value.getYear() < 1000 || value.getYear() > 9999 || value.getNano() % 1000 != 0) {
			throw new ApiException(400, "INVALID_INPUT", "날짜 및 시각을 확인해 주세요.");
		}
	}

	// 종료와 시작이 같은 예약은 중첩으로 판단하지 않음
	private void checkOverlap(Long staffId, LocalDateTime start, LocalDateTime end, Long excludeId) {
		if (reservationMapper.countOverlaps(staffId, start, end, excludeId) > 0) {
			throw new ApiException(409, "RESERVATION_OVERLAP", "담당자의 해당 시간대에 다른 예약이 있습니다.");
		}
	}

	// 완료 건은 실제 시술명, 그 외에는 예정 시술명 사용
	private ReservationSummary summary(Reservation r) {
		String type = "COMPLETED".equals(r.status()) ? "ACTUAL" : "PLANNED";

		var names = reservationMapper.findItems(r.id(), type).stream().map(ReservationItem::serviceName).toList();

		return ReservationSummary.of(r, names);
	}

	// 최신 결제와 실제 시술 정보를 함께 제공
	private ReservationDetail buildDetail(Reservation r) {
		var planned = reservationMapper.findItems(r.id(), "PLANNED");
		var actual = reservationMapper.findItems(r.id(), "ACTUAL");
		var names = ("COMPLETED".equals(r.status()) ? actual : planned).stream().map(ReservationItem::serviceName)
				.toList();

		long subtotal = subtotal(actual);
		var photos = photoMapper.findActive(r.id()).stream().map(Photo::of).toList();
		var latest = paymentService.latest(r.id());

		long retained = latest != null && "REFUNDED".equals(latest.status()) ? latest.membershipAmount() : 0L;
		String token = TreatmentToken.create(r.id(), actual, latest == null ? null : latest.id(),
				latest == null ? null : latest.status(), retained);

		return new ReservationDetail(r.id(), r.customerId(), r.customerName(), r.customerPhone(), r.staffId(),
				r.staffName(), r.visitType(), r.startAt(), r.endAt(), r.status(), r.paymentStatus(), r.completedAt(),
				names, customer(r.customerId()), r.notes(), planned, actual, photos, subtotal, retained, latest, token);
	}

	// 실제 시술 등록 및 수정 (예정 시술에는 영향 없음)
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public ReservationDetail saveActual(Long id, ActualItemsRequest request) {
		Reservation current = lockReservation(id);

		boolean editable = ("BOOKED".equals(current.status()) && "UNPAID".equals(current.paymentStatus()))
				|| ("COMPLETED".equals(current.status()) && "REFUNDED".equals(current.paymentStatus()));

		if (!editable) {
			throw new ApiException(409, "INVALID_STATE", "실제 시술을 수정할 수 없는 예약 상태입니다.");
		}

		List<ReservationItem> oldItems = reservationMapper.findItems(id, "ACTUAL");
		Map<Long, ReservationItem> oldById = oldItems.stream()
				.collect(Collectors.toMap(ReservationItem::id, item -> item));
		var retained = new HashSet<Long>();
		var items = new ArrayList<ReservationItem>();

		for (var input : request.items()) {
			if (input.id() == null) {
				var service = serviceMapper.findById(input.serviceId());

				if (service == null) {
					throw new ApiException(404, "NOT_FOUND", "시술 항목이 없습니다.");
				}

				// 신규 실제 시술은 현재 시술명과 소요 시간, 직원 확정 가격 사용
				items.add(new ReservationItem(null, service.id(), "ACTUAL", service.name(), input.price(),
						service.durationMinutes()));
			} else {
				var old = oldById.get(input.id());

				// 다른 예약 또는 예정 항목의 ID 및 중복 전달 차단
				if (old == null || !old.serviceId().equals(input.serviceId()) || !retained.add(input.id())) {
					throw new ApiException(400, "INVALID_INPUT", "기존 실제 시술 항목을 확인해 주세요.");
				}

				// 기존 실제 시술의 명칭과 소요 시간 보존, 가격만 변경
				items.add(new ReservationItem(old.id(), old.serviceId(), "ACTUAL", old.serviceName(), input.price(),
						old.durationMinutes()));
			}
		}

		// 전체 금액 검증 후 실제 항목만 변경
		subtotal(items);

		for (var old : oldItems) {
			if (!retained.contains(old.id())) {
				reservationMapper.deleteActual(id, old.id());
			}
		}

		for (var item : items) {
			if (item.id() == null) {
				reservationMapper.insertActual(id, item.serviceId(), item.serviceName(), item.price(),
						item.durationMinutes());
			} else {
				reservationMapper.updateActualPrice(id, item.id(), item.price());
			}
		}

		return buildDetail(requireReservation(id));
	}

	// 예약별 메모 및 회원권 보상 협의 기록 (잔액 변경 없음)
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public ReservationDetail saveNotes(Long id, String notes) {
		lockReservation(id);

		String value = notes == null ? null : notes.strip();
		if (value != null && value.isEmpty()) {
			value = null;
		}

		if (value != null && value.getBytes(StandardCharsets.UTF_8).length > 65535) {
			throw new ApiException(400, "INVALID_INPUT", "메모가 너무 깁니다.");
		}

		reservationMapper.updateNotes(id, value);
		return buildDetail(requireReservation(id));
	}

	// 원 단위 금액 합계의 Long 범위 초과 방지
	private long subtotal(List<ReservationItem> items) {
		try {
			long total = 0;
			for (var item : items) {
				total = Math.addExact(total, item.price());
			}
			return total;
		} catch (ArithmeticException e) {
			throw new ApiException(400, "INVALID_INPUT", "시술 금액 합계가 허용 범위를 초과했습니다.");
		}
	}

	private LocalDateTime now() {
		return LocalDateTime.now(ZoneId.of("Asia/Seoul")).truncatedTo(ChronoUnit.MICROS);
	}
}