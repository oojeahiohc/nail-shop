package com.nailshop.service;

import com.nailshop.dto.reservation.DashboardResponse;
import com.nailshop.dto.reservation.StatusCount;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class DashboardService {

    private final ReservationService reservationService;

    public DashboardService(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    // 매장 기준 당일 일정 및 표시 상태별 건수 집계
    public DashboardResponse today() {
        LocalDate date = LocalDate.now(ZoneId.of("Asia/Seoul"));
        var reservations = reservationService.calendar(
                date.atStartOfDay(), date.plusDays(1).atStartOfDay(), null);

        var counts = List.of("BOOKED", "COMPLETED", "CANCELLED", "NO_SHOW", "REFUNDED")
                .stream()
                .map(status -> new StatusCount(status, reservations.stream()
                        .filter(item -> status.equals(item.displayStatus())).count()))
                .toList();

        return new DashboardResponse(date, reservations, counts);
    }
}