package com.nailshop.dto.payment;

import com.nailshop.domain.Payment;
import com.nailshop.domain.PaymentItem;
import java.time.LocalDateTime;
import java.util.List;

// 결제 상세 정보
public record PaymentDetail(
    Long id,
    Long reservationId,
    Long customerId,
    String customerName,
    Integer attemptNo,
    String status,
    Long subtotalAmount,
    Long discountAmount,
    Long totalAmount,
    Long retainedMembershipAmount,
    List<MethodAmount> methods,
    List<PaymentItem> items,
    LocalDateTime paidAt,
    Long paidBy,
    String cancelReason,
    LocalDateTime cancelledAt,
    Long cancelledBy,
    Long cancelledAmount,
    Long effectiveAmount
) {
    // 실제 수납 취소 금액에는 회원권 차감액 미포함
    public static PaymentDetail of(Payment payment, List<MethodAmount> methods,
            List<PaymentItem> items) {
        long cancelled = "REFUNDED".equals(payment.status())
                ? methods.stream().filter(m -> !"MEMBERSHIP".equals(m.method()))
                    .mapToLong(MethodAmount::amount).sum()
                : 0L;

        return new PaymentDetail(payment.id(), payment.reservationId(),
                payment.customerId(), payment.customerName(), payment.attemptNo(),
                payment.status(), payment.subtotalAmount(), payment.discountAmount(),
                payment.totalAmount(), payment.retainedMembershipAmount(), methods,
                items, payment.paidAt(), payment.paidBy(), payment.cancelReason(),
                payment.cancelledAt(), payment.cancelledBy(), cancelled,
                payment.totalAmount() - cancelled);
    }

    // 취소 후 재결제에서 유지해야 할 누적 회원권 차감액
    public long membershipAmount() {
        return retainedMembershipAmount + methods.stream()
                .filter(m -> "MEMBERSHIP".equals(m.method()))
                .mapToLong(MethodAmount::amount).sum();
    }
    
    // 해당 결제에서 실제 수납한 현금, 카드, 계좌이체 합계
    public long receivedAmount() {
        return methods.stream()
                .filter(method -> !"MEMBERSHIP".equals(method.method()))
                .mapToLong(MethodAmount::amount).sum();
    }
}