package com.nailshop.dto.reservation;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

// 실제 시술 항목 및 확정 금액 요청
public record ActualInput(
    // 기존 실제 시술 행 ID, 신규 항목은 null
    @Positive Long id,
    @NotNull @Positive Long serviceId,
    @NotNull @PositiveOrZero Long price
) {}