-- 사용자 계정 및 권한 관리 테이블
CREATE TABLE users (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    name VARCHAR(50) NOT NULL,
    role VARCHAR(10) NOT NULL CHECK (role IN ('ADMIN', 'STAFF')),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 시술 항목별 이름, 가격 및 소요 시간 관리 테이블
CREATE TABLE services (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL UNIQUE,
    price BIGINT NOT NULL CHECK (price >= 0),
    duration_minutes INT NOT NULL CHECK (duration_minutes > 0),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 회원권 상품별 판매 가격 및 기본 추가 적립액 관리 테이블
CREATE TABLE membership_products (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL UNIQUE,
    price BIGINT NOT NULL CHECK (price > 0),
    bonus_amount BIGINT NOT NULL CHECK (bonus_amount >= 0),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 고객 이름, 전화번호 및 공통 특이사항 관리 테이블
CREATE TABLE customers (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(50) NOT NULL,
    phone VARCHAR(20) NOT NULL UNIQUE,
    notes TEXT,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),
    INDEX idx_customers_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 고객 예약 일정, 담당자, 방문 유형 및 예약·결제 상태 관리 테이블
CREATE TABLE reservations (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    customer_id BIGINT NOT NULL,
    staff_id BIGINT NOT NULL,
    created_by BIGINT NOT NULL,
    visit_type VARCHAR(12) NOT NULL
        CHECK (visit_type IN ('ADVANCE', 'WALK_IN')),
    start_at DATETIME(6) NOT NULL,
    end_at DATETIME(6) NOT NULL CHECK (end_at > start_at),
    status VARCHAR(12) NOT NULL DEFAULT 'BOOKED'
        CHECK (status IN ('BOOKED', 'COMPLETED', 'CANCELLED', 'NO_SHOW')),
    payment_status VARCHAR(12) NOT NULL DEFAULT 'UNPAID'
        CHECK (payment_status IN ('UNPAID', 'PAID', 'REFUNDED')),
    notes TEXT,
    completed_at DATETIME(6),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),
    FOREIGN KEY (customer_id) REFERENCES customers(id)
        ON UPDATE RESTRICT ON DELETE RESTRICT,
    FOREIGN KEY (staff_id) REFERENCES users(id)
        ON UPDATE RESTRICT ON DELETE RESTRICT,
    FOREIGN KEY (created_by) REFERENCES users(id)
        ON UPDATE RESTRICT ON DELETE RESTRICT,
    INDEX idx_reservations_staff_time (staff_id, start_at, end_at),
    INDEX idx_reservations_start_status (start_at, status),
    INDEX idx_reservations_customer_start (customer_id, start_at, id),
    INDEX idx_reservations_customer_completed (customer_id, completed_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 회원권 구매 및 충전 건별 수납액, 적립액, 잔액, 유효기간 및 환불 정보 관리 테이블
CREATE TABLE membership_purchases (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    customer_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    product_name VARCHAR(100) NOT NULL,
    paid_amount BIGINT NOT NULL CHECK (paid_amount > 0),
    bonus_amount BIGINT NOT NULL CHECK (bonus_amount >= 0),
    remaining_amount BIGINT NOT NULL
        CHECK (remaining_amount >= 0
            AND remaining_amount <= paid_amount + bonus_amount),
    payment_method VARCHAR(12) NOT NULL
        CHECK (payment_method IN ('CASH', 'CARD', 'TRANSFER')),
    status VARCHAR(12) NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE', 'EXHAUSTED', 'EXPIRED', 'REFUNDED')),
    purchased_at DATETIME(6) NOT NULL,
    expires_at DATETIME(6) NOT NULL CHECK (expires_at > purchased_at),
    purchased_by BIGINT NOT NULL,
    expired_at DATETIME(6),
    refund_amount BIGINT CHECK (refund_amount > 0),
    refund_method VARCHAR(12)
        CHECK (refund_method IN ('CASH', 'CARD', 'TRANSFER')),
    refund_reason VARCHAR(500),
    refunded_at DATETIME(6),
    refunded_by BIGINT,
    request_key CHAR(36) NOT NULL UNIQUE,
    FOREIGN KEY (customer_id) REFERENCES customers(id)
        ON UPDATE RESTRICT ON DELETE RESTRICT,
    FOREIGN KEY (product_id) REFERENCES membership_products(id)
        ON UPDATE RESTRICT ON DELETE RESTRICT,
    FOREIGN KEY (purchased_by) REFERENCES users(id)
        ON UPDATE RESTRICT ON DELETE RESTRICT,
    FOREIGN KEY (refunded_by) REFERENCES users(id)
        ON UPDATE RESTRICT ON DELETE RESTRICT,
    INDEX idx_membership_customer_available (customer_id, status, expires_at, id),
    INDEX idx_membership_customer_purchased (customer_id, purchased_at, id),
    INDEX idx_membership_purchased (purchased_at),
    INDEX idx_membership_refunded (refunded_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 예약별 예정 및 실제 시술명, 가격, 소요 시간 스냅샷 관리 테이블
CREATE TABLE reservation_items (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    reservation_id BIGINT NOT NULL,
    service_id BIGINT NOT NULL,
    item_type VARCHAR(10) NOT NULL
        CHECK (item_type IN ('PLANNED', 'ACTUAL')),
    service_name VARCHAR(100) NOT NULL,
    price BIGINT NOT NULL CHECK (price >= 0),
    duration_minutes INT NOT NULL CHECK (duration_minutes > 0),
    FOREIGN KEY (reservation_id) REFERENCES reservations(id)
        ON UPDATE RESTRICT ON DELETE RESTRICT,
    FOREIGN KEY (service_id) REFERENCES services(id)
        ON UPDATE RESTRICT ON DELETE RESTRICT,
    INDEX idx_reservation_items_type (reservation_id, item_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 예약별 시술 사진의 저장 위치 및 삭제 요청 정보 관리 테이블
CREATE TABLE reservation_photos (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    reservation_id BIGINT NOT NULL,
    uploaded_by BIGINT NOT NULL,
    storage_provider VARCHAR(12) NOT NULL
        CHECK (storage_provider IN ('CLOUDINARY', 'LOCAL')),
    storage_key VARCHAR(255) NOT NULL,
    mime_type VARCHAR(20) NOT NULL
        CHECK (mime_type IN ('image/jpeg', 'image/png')),
    size_bytes INT NOT NULL CHECK (size_bytes BETWEEN 1 AND 5242880),
    delete_requested_at DATETIME(6),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    FOREIGN KEY (reservation_id) REFERENCES reservations(id)
        ON UPDATE RESTRICT ON DELETE RESTRICT,
    FOREIGN KEY (uploaded_by) REFERENCES users(id)
        ON UPDATE RESTRICT ON DELETE RESTRICT,
    INDEX idx_reservation_photos_active (reservation_id, delete_requested_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 시술 결제 및 취소 후 재결제의 원본 기록
CREATE TABLE payments (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    reservation_id BIGINT NOT NULL,
    attempt_no INT NOT NULL CHECK (attempt_no > 0),
    status VARCHAR(12) NOT NULL CHECK (status IN ('PAID', 'REFUNDED')),
    subtotal_amount BIGINT NOT NULL CHECK (subtotal_amount >= 0),
    discount_amount BIGINT NOT NULL CHECK (discount_amount BETWEEN 0 AND subtotal_amount),
    total_amount BIGINT NOT NULL CHECK (total_amount = subtotal_amount - discount_amount),
    retained_membership_amount BIGINT NOT NULL DEFAULT 0
        CHECK (retained_membership_amount BETWEEN 0 AND total_amount),
    paid_at DATETIME(6) NOT NULL,
    paid_by BIGINT NOT NULL,
    cancel_reason VARCHAR(500),
    cancelled_at DATETIME(6),
    cancelled_by BIGINT,
    request_key CHAR(36) NOT NULL UNIQUE,
    CHECK ((status = 'PAID' AND cancel_reason IS NULL
        AND cancelled_at IS NULL AND cancelled_by IS NULL)
        OR (status = 'REFUNDED' AND cancel_reason IS NOT NULL
        AND cancelled_at IS NOT NULL AND cancelled_by IS NOT NULL)),
    UNIQUE (reservation_id, attempt_no),
    INDEX idx_payments_paid (paid_at),
    INDEX idx_payments_cancelled (cancelled_at),
    FOREIGN KEY (reservation_id) REFERENCES reservations(id)
        ON UPDATE RESTRICT ON DELETE RESTRICT,
    FOREIGN KEY (paid_by) REFERENCES users(id)
        ON UPDATE RESTRICT ON DELETE RESTRICT,
    FOREIGN KEY (cancelled_by) REFERENCES users(id)
        ON UPDATE RESTRICT ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 결제 수단별 사용 금액 기록 (현금, 카드, 계좌이체, 회원권)
CREATE TABLE payment_methods (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    payment_id BIGINT NOT NULL,
    method VARCHAR(12) NOT NULL
        CHECK (method IN ('CASH', 'CARD', 'TRANSFER', 'MEMBERSHIP')),
    amount BIGINT NOT NULL CHECK (amount > 0),
    UNIQUE (payment_id, method),
    FOREIGN KEY (payment_id) REFERENCES payments(id)
        ON UPDATE RESTRICT ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 결제 당시 시술명, 가격, 할인 및 회원권 배분 스냅샷
CREATE TABLE payment_items (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    payment_id BIGINT NOT NULL,
    service_id BIGINT NOT NULL,
    service_name VARCHAR(100) NOT NULL,
    price BIGINT NOT NULL CHECK (price >= 0),
    discount_amount BIGINT NOT NULL CHECK (discount_amount BETWEEN 0 AND price),
    membership_share BIGINT NOT NULL
        CHECK (membership_share BETWEEN 0 AND price - discount_amount),
    INDEX idx_payment_items_service (payment_id, service_id),
    FOREIGN KEY (payment_id) REFERENCES payments(id)
        ON UPDATE RESTRICT ON DELETE RESTRICT,
    FOREIGN KEY (service_id) REFERENCES services(id)
        ON UPDATE RESTRICT ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 구매 건별 신규 회원권 차감 이력
CREATE TABLE membership_usages (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    purchase_id BIGINT NOT NULL,
    payment_id BIGINT NOT NULL,
    amount BIGINT NOT NULL CHECK (amount > 0),
    used_at DATETIME(6) NOT NULL,
    UNIQUE (payment_id, purchase_id),
    INDEX idx_membership_usages_purchase (purchase_id, used_at, id),
    FOREIGN KEY (purchase_id) REFERENCES membership_purchases(id)
        ON UPDATE RESTRICT ON DELETE RESTRICT,
    FOREIGN KEY (payment_id) REFERENCES payments(id)
        ON UPDATE RESTRICT ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

