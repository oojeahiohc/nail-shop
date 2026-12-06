package com.nailshop.dto.reservation;

import java.time.LocalDate;
import java.util.List;

// 당일 일정 및 상태별 건수 응답
public record DashboardResponse(
    LocalDate date,
    List<ReservationSummary> reservations,
    List<StatusCount> counts
) {}