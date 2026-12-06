package com.nailshop.domain;

import java.time.LocalDateTime;

// 결제 원본과 고객 조회 정보
public record Payment(
    Long id,
    Long reservationId,
    Long customerId,
    String customerName,
    Integer attemptNo,
    String status,
    Long subtotalAmount,
    Long discountAmount,
    Long totalAmount,
    Long retainedMembershipAmount,
    LocalDateTime paidAt,
    Long paidBy,
    String cancelReason,
    LocalDateTime cancelledAt,
    Long cancelledBy
) {}