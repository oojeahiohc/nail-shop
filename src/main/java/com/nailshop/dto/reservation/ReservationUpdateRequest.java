package com.nailshop.dto.reservation;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import java.time.LocalDateTime;
import java.util.List;

// 일정, 방문 유형 및 예정 시술 변경 요청
public record ReservationUpdateRequest(
    @NotNull @Positive Long staffId,

    @NotBlank
    @Pattern(regexp = "ADVANCE|WALK_IN", message = "방문 유형을 확인해 주세요.")
    String visitType,

    @NotNull LocalDateTime startAt,
    @NotEmpty List<@NotNull @Valid PlannedInput> plannedItems
) {}