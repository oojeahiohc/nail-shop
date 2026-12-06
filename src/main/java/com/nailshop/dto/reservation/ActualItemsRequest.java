package com.nailshop.dto.reservation;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

// 실제 시술 목록 저장 요청
public record ActualItemsRequest(
    @NotEmpty List<@NotNull @Valid ActualInput> items
) {}