package com.nailshop.controller;

import com.nailshop.dto.common.Page;
import com.nailshop.dto.reservation.ReservationCreateRequest;
import com.nailshop.dto.reservation.ReservationDetail;
import com.nailshop.dto.reservation.ReservationStatusRequest;
import com.nailshop.dto.reservation.ReservationSummary;
import com.nailshop.dto.reservation.ReservationUpdateRequest;
import com.nailshop.service.AuthService.AccountPrincipal;
import com.nailshop.service.ReservationService;
import jakarta.validation.Valid;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.nailshop.dto.reservation.ActualItemsRequest;
import com.nailshop.dto.reservation.NotesRequest;

@RestController
@RequestMapping("/api/reservations")
public class ReservationController {

    private final ReservationService reservationService;

    public ReservationController(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    // 날짜 및 담당자별 일정 조회
    @GetMapping("/calendar")
    public List<ReservationSummary> calendar(
            @RequestParam("start") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime start,
            @RequestParam("end") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime end,
            @RequestParam(name = "staff_id", required = false) Long staffId) {
        return reservationService.calendar(start, end, staffId);
    }

    // 고객별 예약 및 방문 이력 검색
    @GetMapping
    public Page<ReservationSummary> reservations(
            @RequestParam(name = "q", required = false) String q,
            @RequestParam(name = "customer_id", required = false) Long customerId,
            @RequestParam(name = "page", defaultValue = "1") int page) {
        return reservationService.search(q, customerId, page);
    }

    // 신규 예약 등록, 로그인 계정을 등록 담당자로 기록
    @PostMapping
    public ResponseEntity<ReservationDetail> create(
            @Valid @RequestBody ReservationCreateRequest request,
            @AuthenticationPrincipal AccountPrincipal user) {
        return ResponseEntity.status(201)
                .body(reservationService.create(request, user.getId()));
    }

    // 예약 상세 조회
    @GetMapping("/{reservation_id}")
    public ReservationDetail detail(@PathVariable("reservation_id") Long id) {
        return reservationService.detail(id);
    }

    // 기존 예약 일정 및 방문 유형 변경
    @PutMapping("/{reservation_id}")
    public ReservationDetail update(@PathVariable("reservation_id") Long id,
            @Valid @RequestBody ReservationUpdateRequest request) {
        return reservationService.update(id, request);
    }

    // 예약 취소 및 노쇼 처리
    @PatchMapping("/{reservation_id}/status")
    public ReservationSummary status(@PathVariable("reservation_id") Long id,
            @Valid @RequestBody ReservationStatusRequest request) {
        return reservationService.changeStatus(id, request.status());
    }
    
    // 실제 시술 항목 및 금액 저장
    @PutMapping("/{reservation_id}/actual-items")
    public ReservationDetail actualItems(@PathVariable("reservation_id") Long id,
            @Valid @RequestBody ActualItemsRequest request) {
        return reservationService.saveActual(id, request);
    }

    // 예약별 시술 및 보상 협의 메모 저장
    @PatchMapping("/{reservation_id}/notes")
    public ReservationDetail notes(@PathVariable("reservation_id") Long id,
            @RequestBody NotesRequest request) {
        return reservationService.saveNotes(id, request.notes());
    }
}