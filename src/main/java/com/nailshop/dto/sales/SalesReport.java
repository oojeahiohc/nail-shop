package com.nailshop.dto.sales;

import java.time.LocalDate;
import java.util.List;

// 매출 집계 응답
public record SalesReport(
    LocalDate start,
    LocalDate end,
    String period,
    SalesTotals totals,
    List<SalesTrend> trends,
    List<ServiceSales> byService,
    List<MethodSales> byMethod
) {
    public record SalesTotals(
        long serviceReceipts,
        long membershipReceipts,
        long serviceCancellations,
        long membershipRefunds,
        long netReceipts,
        long treatmentAmount
    ) {
        // 실제 수납액에서 실제 취소액 및 환불액을 차감
        public static SalesTotals of(long serviceReceipts, long membershipReceipts,
                long serviceCancellations, long membershipRefunds, long treatmentAmount) {
            long received = Math.addExact(serviceReceipts, membershipReceipts);
            long refunded = Math.addExact(serviceCancellations, membershipRefunds);

            return new SalesTotals(serviceReceipts, membershipReceipts,
                    serviceCancellations, membershipRefunds,
                    Math.subtractExact(received, refunded), treatmentAmount);
        }

        // 기간별 집계값을 합산하여 전체 기간 합계 산정
        public SalesTotals plus(SalesTotals other) {
            return of(
                    Math.addExact(serviceReceipts, other.serviceReceipts),
                    Math.addExact(membershipReceipts, other.membershipReceipts),
                    Math.addExact(serviceCancellations, other.serviceCancellations),
                    Math.addExact(membershipRefunds, other.membershipRefunds),
                    Math.addExact(treatmentAmount, other.treatmentAmount));
        }
    }

    public record SalesTrend(LocalDate periodStart, SalesTotals totals) {}

    public record ServiceSales(Long serviceId, String serviceName, long treatmentAmount) {}

    public record MethodSales(String method, long netReceipts, long treatmentAmount) {}
}