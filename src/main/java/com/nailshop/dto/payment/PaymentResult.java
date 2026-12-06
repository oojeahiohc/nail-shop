package com.nailshop.dto.payment;

// 결제 저장 결과
public record PaymentResult(
    PaymentDetail payment,
    String reservationStatus,
    String paymentStatus,
    Long availableBalance
) {}