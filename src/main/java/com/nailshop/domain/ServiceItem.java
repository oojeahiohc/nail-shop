package com.nailshop.domain;

public record ServiceItem(
    Long id,
    String name,
    Long price,
    Integer durationMinutes
) {}