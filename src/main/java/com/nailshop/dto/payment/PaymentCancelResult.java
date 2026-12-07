package com.nailshop.dto.payment;

// 결제 취소 결과
public record PaymentCancelResult(
    PaymentDetail payment,
    String reservationStatus,
    String paymentStatus,
    Long cancelledAmount
) {}