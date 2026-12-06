package com.nailshop.dto.reservation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

// 취소 및 노쇼 요청
public record ReservationStatusRequest(
    @NotBlank
    @Pattern(regexp = "CANCELLED|NO_SHOW", message = "예약 상태를 확인해 주세요.")
    String status
) {}