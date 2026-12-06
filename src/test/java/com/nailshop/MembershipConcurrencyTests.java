package com.nailshop;

import com.nailshop.dto.membership.MembershipPurchaseRequest;
import com.nailshop.dto.membership.MembershipRefundRequest;
import com.nailshop.exception.ApiException;
import com.nailshop.service.MembershipService;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

// 중복 구매 및 동시 환불 테스트
@SpringBootTest
@ActiveProfiles("test")
class MembershipConcurrencyTests {

    @Autowired
    MembershipService membershipService;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Test
    void duplicatePurchaseAndConcurrentRefund() throws Exception {
        // 실제 개발 DB 및 기존 데이터에 대한 변경 방지
        assertThat(jdbc.queryForObject("SELECT DATABASE()", String.class))
                .isEqualTo("nail_shop_test");
        for (String table : List.of("users", "customers", "membership_products",
                "membership_purchases")) {
            assertThat(jdbc.queryForObject(
                    "SELECT COUNT(*) FROM " + table, Long.class)).isZero();
        }

        String username = "test-" + UUID.randomUUID();
        String phone = "01000009999";
        String productName = "동시성 테스트 상품";
        UUID requestKey = UUID.randomUUID();

        try {
            // 독립 트랜잭션에서 조회할 테스트 데이터 준비
            jdbc.update("""
                    INSERT INTO users (username, password_hash, name, role)
                    VALUES (?, ?, ?, 'ADMIN')
                    """, username, passwordEncoder.encode(UUID.randomUUID().toString()),
                    "테스트 관리자");

            jdbc.update("INSERT INTO customers (name, phone) VALUES (?, ?)",
                    "테스트 고객", phone);

            jdbc.update("""
                    INSERT INTO membership_products (name, price, bonus_amount)
                    VALUES (?, 300000, 30000)
                    """, productName);

            Long userId = jdbc.queryForObject(
                    "SELECT id FROM users WHERE username = ?", Long.class, username);
            Long customerId = jdbc.queryForObject(
                    "SELECT id FROM customers WHERE phone = ?", Long.class, phone);
            Long productId = jdbc.queryForObject(
                    "SELECT id FROM membership_products WHERE name = ?", Long.class, productName);

            var request = new MembershipPurchaseRequest(
                    customerId, productId, 300000L, 50000L, "CARD", requestKey);

            // 같은 요청 키로 동시에 구매, 한 건만 저장
            assertThat(race(() -> {
                membershipService.purchase(request, userId);
                return "OK";
            })).containsExactlyInAnyOrder("OK", "DUPLICATE_REQUEST");

            assertThat(jdbc.queryForObject("""
                    SELECT COUNT(*) FROM membership_purchases WHERE request_key = ?
                    """, Long.class, requestKey.toString())).isEqualTo(1L);

            Long purchaseId = jdbc.queryForObject("""
                    SELECT id FROM membership_purchases WHERE request_key = ?
                    """, Long.class, requestKey.toString());

            var refund = new MembershipRefundRequest(100000L, "CARD", "동시 환불 검증");

            // 동일 구매 건 동시 환불, 먼저 성공한 요청만 반영
            assertThat(race(() -> {
                membershipService.refund(purchaseId, refund, userId);
                return "OK";
            })).containsExactlyInAnyOrder("OK", "INVALID_STATE");

            var item = membershipService.getPurchases(customerId, 1).items().getFirst();
            assertThat(item.status()).isEqualTo("REFUNDED");
            assertThat(item.paidAmount()).isEqualTo(300000L);
            assertThat(item.bonusAmount()).isEqualTo(50000L);
            assertThat(item.remainingAmount()).isEqualTo(350000L);
            assertThat(item.availableAmount()).isZero();
            assertThat(item.refundAmount()).isEqualTo(100000L);
            assertThat(item.refundedBy()).isEqualTo(userId);

        } finally {
            // 테스트에서 만든 데이터만 외래키 역순으로 정리
            jdbc.update("DELETE FROM membership_purchases WHERE request_key = ?",
                    requestKey.toString());
            jdbc.update("DELETE FROM membership_products WHERE name = ?", productName);
            jdbc.update("DELETE FROM customers WHERE phone = ?", phone);
            jdbc.update("DELETE FROM users WHERE username = ?", username);
        }
    }

    // 두 스레드에서 동일 작업을 동시에 실행
    private List<String> race(Supplier<String> action) throws Exception {
        var barrier = new CyclicBarrier(2);

        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> attempt(action, barrier));
            var second = executor.submit(() -> attempt(action, barrier));
            return List.of(first.get(20, TimeUnit.SECONDS),
                    second.get(20, TimeUnit.SECONDS));
        }
    }

    private String attempt(Supplier<String> action, CyclicBarrier barrier)
            throws Exception {
        barrier.await(5, TimeUnit.SECONDS);

        try {
            return action.get();
        } catch (ApiException e) {
            assertThat(e.getStatus()).isEqualTo(409);
            return e.getError().code();
        }
    }
}