package com.nailshop.controller;

import com.nailshop.dto.common.Page;
import com.nailshop.dto.payment.PaymentDetail;
import com.nailshop.dto.payment.PaymentRequest;
import com.nailshop.dto.payment.PaymentResult;
import com.nailshop.service.AuthService.AccountPrincipal;
import com.nailshop.service.PaymentService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.nailshop.dto.payment.PaymentCancelRequest;
import com.nailshop.dto.payment.PaymentCancelResult;

@RestController
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @GetMapping("/api/payments")
    public Page<PaymentDetail> payments(
            @RequestParam(name = "customer_id", required = false) Long customerId,
            @RequestParam(name = "reservation_id", required = false) Long reservationId,
            @RequestParam(name = "page", defaultValue = "1") int page) {
        return paymentService.getPayments(customerId, reservationId, page);
    }

    @PostMapping("/api/reservations/{reservation_id}/payments")
    public ResponseEntity<PaymentResult> register(
            @PathVariable("reservation_id") Long reservationId,
            @Valid @RequestBody PaymentRequest request,
            @AuthenticationPrincipal AccountPrincipal user) {
        return ResponseEntity.status(201)
                .body(paymentService.register(reservationId, request, user.getId()));
    }
    // 최신 결제의 실제 수납액 전체 취소 기록
    @PostMapping("/api/payments/{payment_id}/cancel")
    public PaymentCancelResult cancel(
            @PathVariable("payment_id") Long paymentId,
            @Valid @RequestBody PaymentCancelRequest request,
            @AuthenticationPrincipal AccountPrincipal user) {
        return paymentService.cancel(paymentId, request, user.getId());
    }
}