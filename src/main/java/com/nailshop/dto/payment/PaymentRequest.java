package com.nailshop.dto.payment;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import java.util.List;
import java.util.UUID;

// 결제 정보 및 중복 요청 식별자
public record PaymentRequest(
    @NotBlank @Pattern(regexp = "[0-9a-f]{64}") String expectedTreatmentToken,
    @NotNull @PositiveOrZero Long discountAmount,
    @NotNull List<@NotNull @Valid MethodAmount> methods,
    @NotNull UUID requestKey
) {}