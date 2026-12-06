package com.nailshop.domain;

// 예정 시술 및 실제 시술 스냅샷
public record ReservationItem(
    Long id,
    Long serviceId,
    String itemType,
    String serviceName,
    Long price,
    Integer durationMinutes
) {}