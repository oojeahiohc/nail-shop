package com.nailshop.dto.reservation;

import com.nailshop.domain.Reservation;
import java.time.LocalDateTime;
import java.util.List;

// 일정 및 방문 이력 응답
public record ReservationSummary(
    Long id,
    Long customerId,
    String customerName,
    String customerPhone,
    Long staffId,
    String staffName,
    String visitType,
    LocalDateTime startAt,
    LocalDateTime endAt,
    String status,
    String paymentStatus,
    LocalDateTime completedAt,
    List<String> serviceNames
) {
    // 예약 조회 모델과 시술명 목록을 응답으로 변환
    public static ReservationSummary of(Reservation r, List<String> names) {
        return new ReservationSummary(r.id(), r.customerId(), r.customerName(),
                r.customerPhone(), r.staffId(), r.staffName(), r.visitType(),
                r.startAt(), r.endAt(), r.status(), r.paymentStatus(),
                r.completedAt(), names);
    }

    // 예약 상태와 결제 상태를 종합한 화면 표시용 코드
    public String displayStatus() {
        return "COMPLETED".equals(status) && "REFUNDED".equals(paymentStatus)
                ? "REFUNDED" : status;
    }
}