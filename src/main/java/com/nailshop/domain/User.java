package com.nailshop.domain;

import java.time.LocalDateTime;

public record User(
    Long id,
    String username,
    String passwordHash,
    String name,
    String role,
    LocalDateTime createdAt,
    LocalDateTime updatedAt
) {}