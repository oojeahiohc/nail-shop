package com.nailshop.dto.reservation;

import com.nailshop.domain.ReservationPhoto;
import java.time.LocalDateTime;

// 사진 조회 응답
public record Photo(
    Long id,
    String mimeType,
    Integer sizeBytes,
    LocalDateTime createdAt,
    String url
) {
    // 저장소 주소 및 인증 정보 대신 내부 조회 경로 제공
    public static Photo of(ReservationPhoto photo) {
        return new Photo(photo.id(), photo.mimeType(), photo.sizeBytes(),
                photo.createdAt(), "/api/reservations/" + photo.reservationId()
                        + "/photos/" + photo.id());
    }
}