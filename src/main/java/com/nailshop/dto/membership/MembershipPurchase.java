package com.nailshop.dto.membership;

import java.time.LocalDateTime;

// 구매 건별 조회 및 처리 결과
public record MembershipPurchase(
    Long id,
    Long customerId,
    String customerName,
    Long productId,
    String productName,
    Long paidAmount,
    Long bonusAmount,
    Long remainingAmount,
    Long availableAmount,
    String paymentMethod,
    String status,
    LocalDateTime purchasedAt,
    LocalDateTime expiresAt,
    Long purchasedBy,
    LocalDateTime expiredAt,
    Long refundAmount,
    String refundMethod,
    String refundReason,
    LocalDateTime refundedAt,
    Long refundedBy
) {}