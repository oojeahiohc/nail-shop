package com.nailshop.dto.settings;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UserRequest(
    @NotBlank(message = "아이디를 입력해 주세요.")
    @Size(max = 50, message = "아이디는 50자 이하로 입력해 주세요.")
    String username,

    @NotBlank(message = "이름을 입력해 주세요.")
    @Size(max = 50, message = "이름은 50자 이하로 입력해 주세요.")
    String name,

    @NotBlank(message = "권한을 선택해 주세요.")
    @Pattern(regexp = "ADMIN|STAFF", message = "올바른 권한을 선택해 주세요.")
    String role,

    // 등록 시 필수, 수정 시 null 또는 빈 문자열이면 기존 비밀번호 유지
    String password
) {}