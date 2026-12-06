package com.nailshop.dto.reservation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import java.time.LocalDateTime;
import java.util.List;

// 예약 등록 요청
public record ReservationCreateRequest(
    @NotNull @Positive Long customerId,
    @NotNull @Positive Long staffId,

    @NotBlank
    @Pattern(regexp = "ADVANCE|WALK_IN", message = "방문 유형을 확인해 주세요.")
    String visitType,

    @NotNull LocalDateTime startAt,
    @NotEmpty List<@NotNull @Positive Long> serviceIds
) {}