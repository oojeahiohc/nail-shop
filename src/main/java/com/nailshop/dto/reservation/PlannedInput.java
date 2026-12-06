package com.nailshop.dto.reservation;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

// 기존 예정 시술 유지 또는 신규 항목 추가 요청
public record PlannedInput(
    // 기존 항목의 ID, 신규 항목은 null
    @Positive Long id,
    @NotNull @Positive Long serviceId
) {}