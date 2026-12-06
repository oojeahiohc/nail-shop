package com.nailshop.dto.payment;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

// 결제 수단별 금액
public record MethodAmount(
    @NotBlank @Pattern(regexp = "CASH|CARD|TRANSFER|MEMBERSHIP") String method,
    @NotNull @Positive Long amount
) {}