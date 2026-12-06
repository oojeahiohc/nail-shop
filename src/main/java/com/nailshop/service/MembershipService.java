package com.nailshop.service;

import com.nailshop.dto.common.Page;
import com.nailshop.dto.membership.MembershipPurchase;
import com.nailshop.dto.membership.MembershipPurchaseRequest;
import com.nailshop.dto.membership.MembershipRefundRequest;
import com.nailshop.exception.ApiException;
import com.nailshop.mapper.CustomerMapper;
import com.nailshop.mapper.MembershipMapper;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.nailshop.dto.membership.MembershipUsage;

// 구매 및 환불 업무 규칙
@Service
public class MembershipService {

    private final MembershipMapper membershipMapper;
    private final CustomerMapper customerMapper;

    public MembershipService(MembershipMapper membershipMapper,
            CustomerMapper customerMapper) {
        this.membershipMapper = membershipMapper;
        this.customerMapper = customerMapper;
    }

    // 구매 및 충전 이력 조회 (조회 시 만료 상태 반영)
    @Transactional
    public Page<MembershipPurchase> getPurchases(Long customerId, int page) {
        if (page < 1) {
            throw new ApiException(400, "INVALID_INPUT", "페이지는 1 이상이어야 합니다.");
        }

        if (customerId != null) {
            checkCustomer(customerId);
        }

        LocalDateTime now = now();

        // 만료된 잔여 잔액 보유 건의 상태와 만료 시각 기록
        membershipMapper.expireDue(customerId, now);

        long totalCount = membershipMapper.countPurchases(customerId);
        long offset = (page - 1L) * Page.SIZE;

        List<MembershipPurchase> items = offset >= totalCount
                ? List.of()
                : membershipMapper.findPurchases(customerId, now, Page.SIZE, offset);

        return Page.of(items, page, totalCount);
    }

    // 회원권 구매 및 충전 (구매 건별 독립 저장)
    @Transactional
    public MembershipPurchase purchase(MembershipPurchaseRequest request,
            Long userId) {
        String requestKey = request.requestKey().toString();

        // 이미 처리된 동일 요청 확인
        if (membershipMapper.findPurchaseByRequestKey(requestKey, now()) != null) {
            throw new ApiException(409, "DUPLICATE_REQUEST", "이미 처리된 구매 요청입니다.");
        }

        checkCustomer(request.customerId());

        // 상품 행 잠금 후 현재 판매 금액 재확인
        var product = membershipMapper.lockProduct(request.productId());

        if (product == null) {
            throw new ApiException(404, "NOT_FOUND", "회원권 상품이 없습니다.");
        }

        if (!product.price().equals(request.expectedPrice())) {
            throw new ApiException(409, "PAYMENT_DATA_CHANGED",
                    "상품 가격이 변경되었습니다. 판매 금액을 다시 확인해 주세요.");
        }

        // 실제 판매 금액과 직원 확정 적립액의 합계 (Long 범위 초과 방지)
        long remaining;
        try {
            remaining = Math.addExact(product.price(), request.bonusAmount());
        } catch (ArithmeticException e) {
            throw new ApiException(400, "INVALID_INPUT", "적립 금액이 허용 범위를 초과했습니다.");
        }

        LocalDateTime purchasedAt = now();
        LocalDateTime expiresAt = purchasedAt.plusYears(1);

        try {
            membershipMapper.insertPurchase(
                    request.customerId(), product.id(), product.name(),
                    product.price(), request.bonusAmount(), remaining,
                    request.paymentMethod(), purchasedAt, expiresAt,
                    userId, requestKey);
        } catch (DuplicateKeyException e) {
            // 동시 중복 요청도 DB UNIQUE 제약조건으로 차단 및 롤백
            throw new ApiException(409, "DUPLICATE_REQUEST", "이미 처리된 구매 요청입니다.");
        }

        // 자동 생성된 ID를 포함한 구매 결과 반환
        return membershipMapper.findPurchaseByRequestKey(requestKey, purchasedAt);
    } // 정상 종료 시 커밋 및 상품 행 잠금 해제

    // 회원권 자체 환불 (실제 수납 기록과 원본 잔액 보존)
    @Transactional
    public MembershipPurchase refund(Long id, MembershipRefundRequest request,
            Long userId) {
        // 1. 환불 대상 행 잠금 (경합 요청은 먼저 처리된 트랜잭션 종료까지 대기)
        if (membershipMapper.lockPurchase(id) == null) {
            throw new ApiException(404, "NOT_FOUND", "회원권 구매 건이 없습니다.");
        }

        // 2. 잠금 획득 후 최신 상태 및 현재 시각 확인
        LocalDateTime now = now();
        var current = membershipMapper.findPurchaseById(id, now);

        if (!"ACTIVE".equals(current.status())
                || !current.expiresAt().isAfter(now)
                || current.remainingAmount() <= 0) {
            throw new ApiException(409, "INVALID_STATE", "환불할 수 없는 회원권입니다.");
        }

        // 3. 최초 실결제액과 남은 잔액 중 작은 금액이 환불 상한
        long limit = Math.min(current.paidAmount(), current.remainingAmount());

        if (request.refundAmount() > limit) {
            throw new ApiException(409, "REFUND_LIMIT_EXCEEDED",
                    "환불 가능 금액을 초과했습니다.");
        }

        // 4. 실제 환불 정보와 사용 종료 상태 저장
        membershipMapper.refundPurchase(id, request.refundAmount(),
                request.refundMethod(), request.refundReason().strip(), now, userId);

        // 5. 환불 결과 반환 (원본 잔액은 유지, 사용 가능액은 0원)
        return membershipMapper.findPurchaseById(id, now);
    } // 정상 종료 시 커밋 및 구매 행 잠금 해제

    // 고객 존재 여부 확인
    private void checkCustomer(Long customerId) {
        if (customerMapper.findById(customerId) == null) {
            throw new ApiException(404, "NOT_FOUND", "고객이 없습니다.");
        }
    }

    // 매장 기준 시각, DB DATETIME(6) 정밀도와 일치
    private LocalDateTime now() {
        return LocalDateTime.now(ZoneId.of("Asia/Seoul"))
                .truncatedTo(ChronoUnit.MICROS);
    }
    
    @Transactional(readOnly = true)
    public Page<MembershipUsage> getUsages(Long id, int page) {
        if (page < 1) {
            throw new ApiException(400, "INVALID_INPUT", "페이지는 1 이상이어야 합니다.");
        }
        if (membershipMapper.findPurchaseById(id, now()) == null) {
            throw new ApiException(404, "NOT_FOUND", "회원권 구매 건이 없습니다.");
        }

        long count = membershipMapper.countUsages(id);
        long offset = (page - 1L) * Page.SIZE;
        List<MembershipUsage> items = offset >= count ? List.of()
                : membershipMapper.findUsages(id, Page.SIZE, offset);

        return Page.of(items, page, count);
    }
}