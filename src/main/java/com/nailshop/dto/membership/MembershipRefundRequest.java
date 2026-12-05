package com.nailshop.dto.membership;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

// 회원권 자체 환불 요청
public record MembershipRefundRequest(
    @NotNull @Positive Long refundAmount,

    @NotBlank
    @Pattern(regexp = "CASH|CARD|TRANSFER", message = "환불 수단을 확인해 주세요.")
    String refundMethod,

    @NotBlank(message = "환불 사유를 입력해 주세요.")
    @Size(max = 500, message = "환불 사유는 500자 이하로 입력해 주세요.")
    String refundReason
) {}