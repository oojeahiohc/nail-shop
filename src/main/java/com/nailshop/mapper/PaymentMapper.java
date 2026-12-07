package com.nailshop.mapper;

import com.nailshop.domain.Payment;
import com.nailshop.domain.PaymentItem;
import com.nailshop.dto.payment.MethodAmount;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

// 결제 기록과 결제별 스냅샷 및 목록 조회
@Mapper
public interface PaymentMapper {

    // 예약의 가장 최근 결제 조회
    Payment findLatest(@Param("reservationId") Long reservationId);

    // 결제 ID로 결제 정보 조회
    Payment findById(@Param("id") Long id);

    // 중복 결제 요청 확인
    Payment findByRequestKey(@Param("requestKey") String requestKey);

    // 고객별 또는 예약별 결제 건수 조회
    long count(@Param("customerId") Long customerId,
            @Param("reservationId") Long reservationId);

    // 결제 이력 페이지 단위 조회
    List<Payment> findPage(@Param("customerId") Long customerId,
            @Param("reservationId") Long reservationId,
            @Param("limit") int limit, @Param("offset") long offset);

    // 결제 수단별 금액 조회
    List<MethodAmount> findMethods(@Param("paymentId") Long paymentId);

    // 결제 당시 시술별 상세 정보 조회
    List<PaymentItem> findItems(@Param("paymentId") Long paymentId);

    // 결제 기록 등록
    int insert(@Param("reservationId") Long reservationId,
            @Param("attemptNo") int attemptNo, @Param("subtotal") long subtotal,
            @Param("discount") long discount, @Param("total") long total,
            @Param("retained") long retained, @Param("paidAt") LocalDateTime paidAt,
            @Param("paidBy") Long paidBy, @Param("requestKey") String requestKey);

    // 방금 등록한 결제 ID 조회
    long lastInsertId();

    // 결제 수단별 금액 등록
    int insertMethod(@Param("paymentId") Long paymentId,
            @Param("method") String method, @Param("amount") long amount);

    // 결제 당시 시술명, 가격, 할인액 및 회원권 배분액 저장
    int insertItem(@Param("paymentId") Long paymentId,
            @Param("serviceId") Long serviceId, @Param("serviceName") String serviceName,
            @Param("price") long price, @Param("discount") long discount,
            @Param("membershipShare") long membershipShare);
    
    // 취소 요청 결제에 연결된 예약 ID 조회
    Long findReservationId(@Param("id") Long id);

    // 기존 결제 금액과 수단은 유지하고 취소 정보만 기록
    int cancel(@Param("id") Long id, @Param("reason") String reason,
            @Param("cancelledAt") LocalDateTime cancelledAt,
            @Param("cancelledBy") Long cancelledBy);
}