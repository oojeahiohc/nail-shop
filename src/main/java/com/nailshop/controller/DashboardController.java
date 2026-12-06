package com.nailshop.controller;

import com.nailshop.dto.reservation.DashboardResponse;
import com.nailshop.service.DashboardService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    // 당일 예약 일정 및 상태별 건수 조회
    @GetMapping("/api/dashboard")
    public DashboardResponse today() {
        return dashboardService.today();
    }
}