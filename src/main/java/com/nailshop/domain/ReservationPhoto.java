package com.nailshop.domain;

import java.time.LocalDateTime;

// 서버 내부 사진 메타데이터
public record ReservationPhoto(
    Long id,
    Long reservationId,
    Long uploadedBy,
    String storageProvider,
    String storageKey,
    String mimeType,
    Integer sizeBytes,
    LocalDateTime deleteRequestedAt,
    LocalDateTime createdAt
) {}