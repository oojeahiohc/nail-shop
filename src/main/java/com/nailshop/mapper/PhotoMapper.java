package com.nailshop.mapper;

import com.nailshop.domain.ReservationPhoto;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

// 사진 메타데이터 및 삭제 요청 관리
@Mapper
public interface PhotoMapper {

    List<ReservationPhoto> findActive(@Param("reservationId") Long reservationId);

    ReservationPhoto findById(@Param("reservationId") Long reservationId,
            @Param("id") Long id);

    // 삭제 실패로 실제 저장소에 남은 사진도 수량에 포함
    long count(@Param("reservationId") Long reservationId);

    int insert(@Param("reservationId") Long reservationId,
            @Param("uploadedBy") Long uploadedBy,
            @Param("provider") String provider, @Param("key") String key,
            @Param("mimeType") String mimeType, @Param("size") int size);

    long lastInsertId();

    int markDelete(@Param("reservationId") Long reservationId,
            @Param("id") Long id);

    int deleteMarked(@Param("reservationId") Long reservationId,
            @Param("id") Long id);

    List<ReservationPhoto> findPending();
}