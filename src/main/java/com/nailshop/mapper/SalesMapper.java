package com.nailshop.mapper;

import com.nailshop.dto.sales.SalesReport.MethodSales;
import com.nailshop.dto.sales.SalesReport.SalesTotals;
import com.nailshop.dto.sales.SalesReport.SalesTrend;
import com.nailshop.dto.sales.SalesReport.ServiceSales;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface SalesMapper {

    // 기간별 수납, 취소, 환불 및 시술 실적 조회
    List<TrendRow> findTrends(@Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end, @Param("period") String period);

    // 시술 식별자별 실적 조회
    List<ServiceSales> findByService(@Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end);

    // 결제 수단별 실제 수납 매출 및 시술 실적 조회
    List<MethodSales> findByMethod(@Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end);

    // SQL 조회 결과를 기간별 응답 구조로 변환
    record TrendRow(
        LocalDate periodStart,
        long serviceReceipts,
        long membershipReceipts,
        long serviceCancellations,
        long membershipRefunds,
        long treatmentAmount
    ) {
        public SalesTrend toTrend() {
            return new SalesTrend(periodStart, SalesTotals.of(serviceReceipts,
                    membershipReceipts, serviceCancellations,
                    membershipRefunds, treatmentAmount));
        }
    }
}