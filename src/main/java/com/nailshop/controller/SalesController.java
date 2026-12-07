package com.nailshop.controller;

import com.nailshop.dto.sales.SalesReport;
import com.nailshop.service.SalesService;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SalesController {

    private final SalesService salesService;

    public SalesController(SalesService salesService) {
        this.salesService = salesService;
    }

    // 조회 기간 및 집계 단위에 따른 매출 응답
    @GetMapping("/api/sales")
    public SalesReport report(
            @RequestParam("start") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate start,
            @RequestParam("end") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate end,
            @RequestParam("period") String period) {
        return salesService.report(start, end, period);
    }
}