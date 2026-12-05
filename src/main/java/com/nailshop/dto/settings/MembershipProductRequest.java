package com.nailshop.dto.settings;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record MembershipProductRequest(
    @NotBlank(message = "이름을 입력해 주세요.")
    @Size(max = 100, message = "이름은 100자 이하로 입력해 주세요.")
    String name,

    @NotNull(message = "판매 금액을 입력해 주세요.")
    @Positive(message = "판매 금액은 0원보다 커야 합니다.")
    Long price,

    @NotNull(message = "추가 적립액을 입력해 주세요.")
    @PositiveOrZero(message = "추가 적립액은 0원 이상이어야 합니다.")
    Long bonusAmount
) {}