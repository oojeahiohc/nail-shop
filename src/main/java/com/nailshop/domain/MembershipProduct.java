package com.nailshop.domain;

public record MembershipProduct(
    Long id,
    String name,
    Long price,
    Long bonusAmount
) {}