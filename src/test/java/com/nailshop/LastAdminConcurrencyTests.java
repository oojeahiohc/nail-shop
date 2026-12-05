package com.nailshop;

import com.nailshop.dto.settings.UserAccount;
import com.nailshop.dto.settings.UserRequest;
import com.nailshop.exception.ApiException;
import com.nailshop.mapper.UserMapper;
import com.nailshop.service.SettingsService;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

// 동시에 두 관리자 계정을 직원으로 변경하는 경우 트랜잭션 동시성 검증
@SpringBootTest
@ActiveProfiles("test")
class LastAdminConcurrencyTests {

    @Autowired
    UserMapper userMapper;

    @Autowired
    SettingsService settingsService;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Test
    void concurrentDemotionsKeepOneAdmin() throws Exception {
        // 실제 개발용 DB 또는 기존 테스트 계정에 영향을 주지 않도록 실행 조건 확인
        assertThat(jdbc.queryForObject("SELECT DATABASE()", String.class))
                .isEqualTo("nail_shop_test");
        assertThat(userMapper.count()).isZero();

        String first = "test-a-" + UUID.randomUUID();
        String second = "test-b-" + UUID.randomUUID();

        try {
            String hash = passwordEncoder.encode(UUID.randomUUID().toString());

            userMapper.insert(first, hash, "테스트 관리자 A", "ADMIN");
            userMapper.insert(second, hash, "테스트 관리자 B", "ADMIN");

            var a = userMapper.findAccountByUsername(first);
            var b = userMapper.findAccountByUsername(second);
            var barrier = new CyclicBarrier(2);

            // 서로 다른 스레드의 독립 트랜잭션에서 동시에 권한 변경 시도
            try (var executor = Executors.newFixedThreadPool(2)) {
                var resultA = executor.submit(() -> demote(a, barrier));
                var resultB = executor.submit(() -> demote(b, barrier));

                assertThat(List.of(resultA.get(20, TimeUnit.SECONDS),
                        resultB.get(20, TimeUnit.SECONDS)))
                        .containsExactlyInAnyOrder("OK", "LAST_ADMIN");
            }

            assertThat(userMapper.findAllAccounts().stream()
                    .filter(account -> "ADMIN".equals(account.role()))
                    .count()).isEqualTo(1);
        } finally {
            // 테스트에서 생성한 계정만 삭제
            jdbc.update("DELETE FROM users WHERE username IN (?, ?)", first, second);
        }
    }

    private String demote(UserAccount account, CyclicBarrier barrier)
            throws Exception {
        barrier.await(5, TimeUnit.SECONDS);

        try {
            settingsService.updateUser(account.id(), new UserRequest(
                    account.username(), account.name(), "STAFF", null));
            return "OK";
        } catch (ApiException e) {
            assertThat(e.getStatus()).isEqualTo(409);
            return e.getError().code();
        }
    }
}