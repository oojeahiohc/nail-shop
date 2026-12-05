package com.nailshop.dto.customer;

import java.time.LocalDateTime;

// 목록 및 고객 선택 응답
public record CustomerSummary(
    Long id,
    String name,
    String phone,
    boolean hasMembership,
    Long availableBalance,
    LocalDateTime lastVisitAt
) {}