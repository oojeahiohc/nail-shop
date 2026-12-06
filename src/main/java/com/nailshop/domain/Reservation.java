package com.nailshop.domain;

import java.time.LocalDateTime;

// 예약 및 고객 · 담당자 조회 모델
public record Reservation(
    Long id,
    Long customerId,
    String customerName,
    String customerPhone,
    Long staffId,
    String staffName,
    String visitType,
    LocalDateTime startAt,
    LocalDateTime endAt,
    String status,
    String paymentStatus,
    LocalDateTime completedAt,
    String notes
) {}