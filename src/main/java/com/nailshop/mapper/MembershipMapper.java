package com.nailshop.mapper;

import com.nailshop.domain.MembershipProduct;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import com.nailshop.dto.membership.MembershipPurchase;
import java.time.LocalDateTime;
import com.nailshop.dto.membership.MembershipUsage;

@Mapper
public interface MembershipMapper {

	// 전체 회원권 상품 목록 조회
	List<MembershipProduct> findAllProducts();

	// 상품 ID로 회원권 상품 조회
	MembershipProduct findProductById(@Param("id") Long id);

	// 상품명으로 회원권 상품 조회 (등록 후 생성된 ID 확인)
	MembershipProduct findProductByName(@Param("name") String name);

	// 신규 회원권 상품 등록
	int insertProduct(@Param("name") String name, @Param("price") Long price, @Param("bonusAmount") Long bonusAmount);

	// 상품 ID를 기준으로 상품명, 판매 금액, 추가 적립액 수정
	int updateProduct(@Param("id") Long id, @Param("name") String name, @Param("price") Long price,
			@Param("bonusAmount") Long bonusAmount);

	// 구매 시 현재 상품 가격을 확인하기 위한 행 잠금
	MembershipProduct lockProduct(@Param("id") Long id);

	// 고객별 또는 전체 만료 대상 처리
	int expireDue(@Param("customerId") Long customerId, @Param("now") LocalDateTime now);

	// 고객별 또는 전체 구매 건수 조회
	long countPurchases(@Param("customerId") Long customerId);

	// 구매 및 충전 이력 페이지 조회
	List<MembershipPurchase> findPurchases(@Param("customerId") Long customerId, @Param("now") LocalDateTime now,
			@Param("limit") int limit, @Param("offset") long offset);

	// 구매 건 ID로 상세 조회
	MembershipPurchase findPurchaseById(@Param("id") Long id, @Param("now") LocalDateTime now);

	// 중복 확인 및 신규 구매의 생성 ID 조회
	MembershipPurchase findPurchaseByRequestKey(@Param("requestKey") String requestKey,
			@Param("now") LocalDateTime now);

	// 구매 당시 상품 및 금액 정보 저장
	int insertPurchase(@Param("customerId") Long customerId, @Param("productId") Long productId,
			@Param("productName") String productName, @Param("paidAmount") Long paidAmount,
			@Param("bonusAmount") Long bonusAmount, @Param("remainingAmount") Long remainingAmount,
			@Param("paymentMethod") String paymentMethod, @Param("purchasedAt") LocalDateTime purchasedAt,
			@Param("expiresAt") LocalDateTime expiresAt, @Param("purchasedBy") Long purchasedBy,
			@Param("requestKey") String requestKey);

	// 환불 대상 구매 행 잠금 (동시 환불 및 차감 방지)
	Long lockPurchase(@Param("id") Long id);

	// 기존 잔액은 유지하고 환불 정보 및 종료 상태 저장
	int refundPurchase(@Param("id") Long id, @Param("refundAmount") Long refundAmount,
			@Param("refundMethod") String refundMethod, @Param("refundReason") String refundReason,
			@Param("refundedAt") LocalDateTime refundedAt, @Param("refundedBy") Long refundedBy);

	// 고객의 사용 가능 후보 행을 만료일과 ID 순서로 잠금
	List<Long> lockActivePurchases(@Param("customerId") Long customerId);

	int deduct(@Param("id") Long id, @Param("remaining") long remaining, @Param("status") String status);

	int insertUsage(@Param("purchaseId") Long purchaseId, @Param("paymentId") Long paymentId,
			@Param("amount") long amount, @Param("usedAt") LocalDateTime usedAt);

	long countUsages(@Param("purchaseId") Long purchaseId);

	List<MembershipUsage> findUsages(@Param("purchaseId") Long purchaseId, @Param("limit") int limit,
			@Param("offset") long offset);
}