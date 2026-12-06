package com.nailshop.dto.reservation;

import com.nailshop.domain.ReservationItem;
import com.nailshop.dto.customer.CustomerSummary;
import java.time.LocalDateTime;
import java.util.List;
import com.nailshop.dto.payment.PaymentDetail;

// 예약 상세 응답
public record ReservationDetail(
    Long id,
    Long customerId,
    String customerName,
    String customerPhone,
    Long staffId,
    String staffName,
    String visitType,
    LocalDateTime startAt,
    LocalDateTime endAt,
    String status,
    String paymentStatus,
    LocalDateTime completedAt,
    List<String> serviceNames,
    CustomerSummary customer,
    String notes,
    List<ReservationItem> plannedItems,
    List<ReservationItem> actualItems,
    List<Photo> photos,
    Long subtotalAmount,
    Long retainedMembershipAmount,
    PaymentDetail latestPayment,
    String treatmentToken
) {}