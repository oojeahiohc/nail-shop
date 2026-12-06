package com.nailshop;

import com.nailshop.dto.reservation.PlannedInput;
import com.nailshop.dto.reservation.ReservationCreateRequest;
import com.nailshop.dto.reservation.ReservationUpdateRequest;
import com.nailshop.exception.ApiException;
import com.nailshop.service.ReservationService;
import java.time.LocalDateTime;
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

@SpringBootTest
@ActiveProfiles("test")
class ReservationConcurrencyTests {

    @Autowired
    ReservationService service;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Test
    void concurrentBookingsAndStaffChanges() throws Exception {
        // 실제 DB 및 기존 테스트 데이터 보호
        assertThat(jdbc.queryForObject("SELECT DATABASE()", String.class))
                .isEqualTo("nail_shop_test");
        for (String table : List.of("users", "customers", "services",
                "reservations", "reservation_items")) {
            assertThat(jdbc.queryForObject(
                    "SELECT COUNT(*) FROM " + table, Long.class)).isZero();
        }

        String a = "test-a-" + UUID.randomUUID();
        String b = "test-b-" + UUID.randomUUID();
        String phone = "01000009998";
        String serviceName = "예약 동시성 테스트 시술";

        try {
            String hash = passwordEncoder.encode(UUID.randomUUID().toString());

            jdbc.update("""
                    INSERT INTO users (username, password_hash, name, role)
                    VALUES (?, ?, '테스트 담당자 A', 'ADMIN'),
                           (?, ?, '테스트 담당자 B', 'STAFF')
                    """, a, hash, b, hash);

            jdbc.update("INSERT INTO customers (name, phone) VALUES (?, ?)",
                    "테스트 고객", phone);
            jdbc.update("""
                    INSERT INTO services (name, price, duration_minutes)
                    VALUES (?, 30000, 60)
                    """, serviceName);

            Long staffA = jdbc.queryForObject(
                    "SELECT id FROM users WHERE username = ?", Long.class, a);
            Long staffB = jdbc.queryForObject(
                    "SELECT id FROM users WHERE username = ?", Long.class, b);
            Long customer = jdbc.queryForObject(
                    "SELECT id FROM customers WHERE phone = ?", Long.class, phone);
            Long item = jdbc.queryForObject(
                    "SELECT id FROM services WHERE name = ?", Long.class, serviceName);

            LocalDateTime start = LocalDateTime.of(2030, 1, 1, 13, 0);

            // 동일 담당자와 시간대 동시 예약은 한 건만 성공
            var request = new ReservationCreateRequest(
                    customer, staffA, "ADVANCE", start, List.of(item));

            assertThat(race(() -> {
                service.create(request, staffA);
                return "OK";
            }, () -> {
                service.create(request, staffB);
                return "OK";
            })).containsExactlyInAnyOrder("OK", "RESERVATION_OVERLAP");

            assertThat(jdbc.queryForObject(
                    "SELECT COUNT(*) FROM reservations", Long.class)).isEqualTo(1L);
            assertThat(jdbc.queryForObject(
                    "SELECT COUNT(*) FROM reservation_items", Long.class)).isEqualTo(1L);

            // 기존 예약 종료 시각과 신규 시작 시각이 같으면 허용
            var first = service.create(new ReservationCreateRequest(
                    customer, staffA, "ADVANCE", start.plusHours(1), List.of(item)), staffA);
            assertThat(first.endAt()).isEqualTo(start.plusHours(2));

            var second = service.create(new ReservationCreateRequest(
                    customer, staffB, "WALK_IN", start.plusHours(1), List.of(item)), staffB);

            // 두 예약의 담당자를 동시에 바꾸어 같은 시간대에 배정 시도
            LocalDateTime target = start.plusHours(3);
            var updateFirst = new ReservationUpdateRequest(staffB, "WALK_IN", target,
                    List.of(new PlannedInput(first.plannedItems().getFirst().id(), item)));
            var updateSecond = new ReservationUpdateRequest(staffB, "ADVANCE", target,
                    List.of(new PlannedInput(second.plannedItems().getFirst().id(), item)));

            assertThat(race(() -> {
                service.update(first.id(), updateFirst);
                return "OK";
            }, () -> {
                service.update(second.id(), updateSecond);
                return "OK";
            })).containsExactlyInAnyOrder("OK", "RESERVATION_OVERLAP");

            assertThat(jdbc.queryForObject("""
                    SELECT COUNT(*) FROM reservations
                    WHERE staff_id = ? AND start_at = ?
                    """, Long.class, staffB, target)).isEqualTo(1L);

            // 성공한 변경만 방문 유형 반영, 실패한 변경은 원래 정보 유지
            var firstAfter = service.detail(first.id());
            var secondAfter = service.detail(second.id());
            assertThat(List.of(firstAfter.startAt(), secondAfter.startAt()))
                    .containsExactlyInAnyOrder(target, start.plusHours(1));
            assertThat(firstAfter.visitType()).isEqualTo(
                    firstAfter.startAt().equals(target) ? "WALK_IN" : first.visitType());
            assertThat(secondAfter.visitType()).isEqualTo(
                    secondAfter.startAt().equals(target) ? "ADVANCE" : second.visitType());
            assertThat(firstAfter.plannedItems()).isEqualTo(first.plannedItems());
            assertThat(secondAfter.plannedItems()).isEqualTo(second.plannedItems());

        } finally {
            // 테스트에서 생성한 데이터만 외래키 역순으로 정리
            jdbc.update("""
                    DELETE ri FROM reservation_items ri
                    JOIN reservations r ON r.id = ri.reservation_id
                    JOIN customers c ON c.id = r.customer_id
                    WHERE c.phone = ?
                    """, phone);
            jdbc.update("""
                    DELETE r FROM reservations r
                    JOIN customers c ON c.id = r.customer_id
                    WHERE c.phone = ?
                    """, phone);
            jdbc.update("DELETE FROM services WHERE name = ?", serviceName);
            jdbc.update("DELETE FROM customers WHERE phone = ?", phone);
            jdbc.update("DELETE FROM users WHERE username IN (?, ?)", a, b);
        }
    }

    // 독립 트랜잭션을 두 스레드에서 동시에 시작
    private List<String> race(Supplier<String> firstAction,
            Supplier<String> secondAction) throws Exception {
        var barrier = new CyclicBarrier(2);

        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> attempt(firstAction, barrier));
            var second = executor.submit(() -> attempt(secondAction, barrier));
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