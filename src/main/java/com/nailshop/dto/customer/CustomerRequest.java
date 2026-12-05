package com.nailshop.dto.customer;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// 고객 등록 및 수정 요청
public record CustomerRequest(
    @NotBlank(message = "이름을 입력해 주세요.")
    @Size(max = 50, message = "이름은 50자 이하로 입력해 주세요.")
    String name,

    // 전화번호는 정규화 후 길이 및 형식 검증
    @NotBlank(message = "전화번호를 입력해 주세요.")
    String phone,

    String notes
) {}