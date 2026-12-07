package com.nailshop.service;

import com.nailshop.dto.sales.SalesReport;
import com.nailshop.dto.sales.SalesReport.MethodSales;
import com.nailshop.dto.sales.SalesReport.SalesTotals;
import com.nailshop.exception.ApiException;
import com.nailshop.mapper.SalesMapper;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SalesService {

    private final SalesMapper salesMapper;

    public SalesService(SalesMapper salesMapper) {
        this.salesMapper = salesMapper;
    }

    // 여러 집계 SQL이 동일한 시점의 데이터를 읽도록 조회 트랜잭션 적용
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public SalesReport report(LocalDate start, LocalDate end, String period) {
        // 시작일 포함, 종료일 미포함 및 DB 날짜 범위 검증
        if (start == null || end == null || !start.isBefore(end)
                || start.getYear() < 1000 || end.getYear() > 9999) {
            throw new ApiException(400, "INVALID_INPUT", "조회 기간을 확인해 주세요.");
        }
        if (!"DAY".equals(period) && !"MONTH".equals(period)) {
            throw new ApiException(400, "INVALID_INPUT", "집계 단위를 확인해 주세요.");
        }

        var from = start.atStartOfDay();
        var to = end.atStartOfDay();

        var trends = salesMapper.findTrends(from, to, period).stream()
                .map(SalesMapper.TrendRow::toTrend).toList();

        var totals = SalesTotals.of(0, 0, 0, 0, 0);

        for (var trend : trends) {
            totals = totals.plus(trend.totals());
        }

        var byService = salesMapper.findByService(from, to);
        var methodRows = salesMapper.findByMethod(from, to);

        // 거래가 없는 결제 수단도 0원으로 표시
        var byMethod = List.of("CASH", "CARD", "TRANSFER", "MEMBERSHIP").stream()
                .map(method -> methodRows.stream()
                        .filter(row -> row.method().equals(method))
                        .findFirst().orElse(new MethodSales(method, 0, 0)))
                .toList();

        return new SalesReport(start, end, period, totals, trends, byService, byMethod);
    }
}