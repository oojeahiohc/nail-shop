package com.nailshop.mapper;

import com.nailshop.domain.Reservation;
import com.nailshop.domain.ReservationItem;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

// 예약 및 시술 스냅샷
@Mapper
public interface ReservationMapper {

    // 예약 상세 및 상태 변경 대상 조회
    Reservation findById(@Param("id") Long id);

    // 동일 예약의 변경과 상태 전이를 직렬화
    Long lockReservation(@Param("id") Long id);

    // 일정 기간과 담당자 기준 예약 조회
    List<Reservation> findCalendar(@Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end, @Param("staffId") Long staffId);

    // 고객 이름 또는 전화번호 검색 조건에 해당하는 전체 건수
    long count(@Param("q") String q,
            @Param("phoneQuery") String phoneQuery,
            @Param("customerId") Long customerId);

    // 고객별 예약 및 방문 이력 검색
    List<Reservation> findPage(@Param("q") String q,
            @Param("phoneQuery") String phoneQuery,
            @Param("customerId") Long customerId,
            @Param("limit") int limit, @Param("offset") long offset);

    // 예정 또는 실제 시술 스냅샷 조회
    List<ReservationItem> findItems(@Param("id") Long id,
            @Param("type") String type);

    // 취소 및 노쇼 제외, 일정 변경 시 자신의 예약 제외
    long countOverlaps(@Param("staffId") Long staffId,
            @Param("start") LocalDateTime start, @Param("end") LocalDateTime end,
            @Param("excludeId") Long excludeId);

    // 신규 예약 저장
    int insertReservation(@Param("customerId") Long customerId,
            @Param("staffId") Long staffId, @Param("createdBy") Long createdBy,
            @Param("visitType") String visitType,
            @Param("startAt") LocalDateTime startAt,
            @Param("endAt") LocalDateTime endAt);

    // 같은 트랜잭션의 DB 연결에서 방금 생성한 예약 ID 조회
    long lastInsertId();

    // 예약 담당자, 방문 유형 및 시작·종료 시간 변경
    int updateSchedule(@Param("id") Long id, @Param("staffId") Long staffId,
            @Param("visitType") String visitType,
            @Param("startAt") LocalDateTime startAt,
            @Param("endAt") LocalDateTime endAt);

    // 신규 예정 시술 스냅샷 저장
    int insertPlanned(@Param("reservationId") Long reservationId,
            @Param("serviceId") Long serviceId, @Param("name") String name,
            @Param("price") Long price, @Param("duration") Integer duration);

    // 제거하기로 선택한 기존 예정 시술만 삭제
    int deletePlanned(@Param("reservationId") Long reservationId,
            @Param("itemId") Long itemId);

    // 기존 예약 이력을 보존하며 상태만 변경
    int updateStatus(@Param("id") Long id, @Param("status") String status);
    
    // 실제 시술의 등록 당시 정보와 확정 가격 저장
    int insertActual(@Param("reservationId") Long reservationId,
            @Param("serviceId") Long serviceId, @Param("name") String name,
            @Param("price") Long price, @Param("duration") Integer duration);

    // 기존 실제 항목의 가격만 변경
    int updateActualPrice(@Param("reservationId") Long reservationId,
            @Param("itemId") Long itemId, @Param("price") Long price);

    // 제거한 실제 시술만 삭제
    int deleteActual(@Param("reservationId") Long reservationId,
            @Param("itemId") Long itemId);

    // 해당 예약의 시술 및 보상 협의 메모 변경
    int updateNotes(@Param("id") Long id, @Param("notes") String notes);
    
    // 최초 결제 완료
    int completePayment(@Param("id") Long id,
            @Param("completedAt") LocalDateTime completedAt);
    
    // 예약 완료 상태 및 최초 방문일 유지, 결제 상태만 환불로 변경
    int markPaymentRefunded(@Param("id") Long id);

    // 최초 완료 시각 유지, 결제 상태만 다시 결제 완료로 변경
    int completeRepayment(@Param("id") Long id);
}