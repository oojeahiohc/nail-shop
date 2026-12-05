package com.nailshop.dto.settings;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record ServiceRequest(
    @NotBlank(message = "이름을 입력해 주세요.")
    @Size(max = 100, message = "이름은 100자 이하로 입력해 주세요.")
    String name,

    @NotNull(message = "시술 가격을 입력해 주세요.")
    @PositiveOrZero(message = "시술 가격은 0원 이상이어야 합니다.")
    Long price,

    @NotNull(message = "소요 시간을 입력해 주세요.")
    @Positive(message = "소요 시간은 1분 이상이어야 합니다.")
    Integer durationMinutes
) {}