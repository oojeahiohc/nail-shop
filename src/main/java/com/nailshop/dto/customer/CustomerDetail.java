package com.nailshop.dto.customer;

import java.time.LocalDateTime;

// 고객 상세 및 저장 응답
public record CustomerDetail(
    Long id,
    String name,
    String phone,
    boolean hasMembership,
    Long availableBalance,
    LocalDateTime lastVisitAt,
    String notes,
    LocalDateTime createdAt,
    LocalDateTime updatedAt
) {}