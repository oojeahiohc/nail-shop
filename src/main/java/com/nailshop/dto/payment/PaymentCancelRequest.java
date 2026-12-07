package com.nailshop.dto.payment;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// 취소 사유 입력
public record PaymentCancelRequest(
    @NotBlank @Size(max = 500) String cancelReason
) {}