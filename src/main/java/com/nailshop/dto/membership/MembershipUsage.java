package com.nailshop.dto.membership;

import java.time.LocalDateTime;

// 회원권 차감 이력
public record MembershipUsage(
    Long id,
    Long purchaseId,
    Long paymentId,
    Long reservationId,
    Long amount,
    LocalDateTime usedAt
) {}