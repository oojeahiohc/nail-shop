package com.nailshop.domain;

// 결제 시술 및 배분 금액
public record PaymentItem(
    Long id,
    Long serviceId,
    String serviceName,
    Long price,
    Long discountAmount,
    Long membershipShare
) {}