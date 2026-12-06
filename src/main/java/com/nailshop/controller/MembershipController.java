package com.nailshop.controller;

import com.nailshop.dto.common.Page;
import com.nailshop.dto.membership.MembershipPurchase;
import com.nailshop.dto.membership.MembershipPurchaseRequest;
import com.nailshop.dto.membership.MembershipRefundRequest;
import com.nailshop.service.AuthService.AccountPrincipal;
import com.nailshop.service.MembershipService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.nailshop.dto.membership.MembershipUsage;

@RestController
@RequestMapping("/api/memberships")
public class MembershipController {

    private final MembershipService membershipService;

    public MembershipController(MembershipService membershipService) {
        this.membershipService = membershipService;
    }

    // 전체 또는 고객별 회원권 이력 조회
    @GetMapping
    public Page<MembershipPurchase> memberships(
            @RequestParam(name = "customer_id", required = false) Long customerId,
            @RequestParam(name = "page", defaultValue = "1") int page) {
        return membershipService.getPurchases(customerId, page);
    }

    // 구매 및 충전 등록, 담당자는 로그인 계정에서 확인
    @PostMapping
    public ResponseEntity<MembershipPurchase> purchase(
            @Valid @RequestBody MembershipPurchaseRequest request,
            @AuthenticationPrincipal AccountPrincipal user) {
        return ResponseEntity.status(201)
                .body(membershipService.purchase(request, user.getId()));
    }

    // 구매 건별 자체 환불
    @PostMapping("/{purchase_id}/refund")
    public MembershipPurchase refund(
            @PathVariable("purchase_id") Long id,
            @Valid @RequestBody MembershipRefundRequest request,
            @AuthenticationPrincipal AccountPrincipal user) {
        return membershipService.refund(id, request, user.getId());
    }
    
    @GetMapping("/{purchase_id}/usages")
    public Page<MembershipUsage> usages(@PathVariable("purchase_id") Long id,
            @RequestParam(name = "page", defaultValue = "1") int page) {
        return membershipService.getUsages(id, page);
    }
}