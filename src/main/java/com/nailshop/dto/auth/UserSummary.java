package com.nailshop.dto.auth;

// 로그인 성공 시 반환할 사용자 정보 정의, 응답에 비밀번호와 해시 제외
public record UserSummary(Long id, String name, String role) {}