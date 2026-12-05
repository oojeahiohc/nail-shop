package com.nailshop.dto.membership;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.util.UUID;

// 구매 및 충전 요청
public record MembershipPurchaseRequest(
    @NotNull @Positive Long customerId,
    @NotNull @Positive Long productId,

    // 직원이 화면에서 확인한 상품 판매 금액
    @NotNull @Positive Long expectedPrice,

    // 상품의 기본값이 아닌 직원이 확정한 적립액
    @NotNull @PositiveOrZero Long bonusAmount,

    @NotBlank
    @Pattern(regexp = "CASH|CARD|TRANSFER", message = "수납 수단을 확인해 주세요.")
    String paymentMethod,

    // 동일 구매 요청의 중복 저장 방지
    @NotNull UUID requestKey
) {}