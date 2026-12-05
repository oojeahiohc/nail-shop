package com.nailshop.dto.settings;

import java.time.LocalDateTime;

// 비밀번호 및 해시를 포함하지 않는 계정 응답
public record UserAccount(
    Long id,
    String username,
    String name,
    String role,
    LocalDateTime createdAt,
    LocalDateTime updatedAt
) {}