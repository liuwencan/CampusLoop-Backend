-- CampusLoop 第一阶段核心交易基线。
-- 仅保存业务事实和受控引用，密码、验证码及完整实名材料不进入普通业务表。

CREATE TABLE sys_user (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(64) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    nickname VARCHAR(64) NOT NULL,
    avatar_url VARCHAR(512),
    contact_phone_ciphertext VARCHAR(512),
    role VARCHAR(20) NOT NULL DEFAULT 'USER',
    account_status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    version INT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (username)
);

CREATE TABLE campus_identity_verification (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    school_email_ciphertext VARCHAR(512),
    school_email_hash BINARY(32),
    school_email_masked VARCHAR(128),
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    method VARCHAR(20) NOT NULL DEFAULT 'EMAIL',
    material_url VARCHAR(512),
    evidence_description_ciphertext VARCHAR(2048),
    review_reason VARCHAR(500),
    reviewed_by BIGINT,
    reviewed_at DATETIME(6),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version INT NOT NULL DEFAULT 0,
    UNIQUE (user_id),
    UNIQUE (school_email_hash),
    FOREIGN KEY (user_id) REFERENCES sys_user (id),
    FOREIGN KEY (reviewed_by) REFERENCES sys_user (id)
);

CREATE TABLE user_identity_verification (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    real_name_ciphertext VARCHAR(1024),
    id_number_ciphertext VARCHAR(1024),
    id_number_hash BINARY(32),
    id_number_last_four CHAR(4),
    material_url VARCHAR(512),
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    review_reason VARCHAR(500),
    reviewed_by BIGINT,
    reviewed_at DATETIME(6),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version INT NOT NULL DEFAULT 0,
    UNIQUE (user_id),
    UNIQUE (id_number_hash),
    FOREIGN KEY (user_id) REFERENCES sys_user (id),
    FOREIGN KEY (reviewed_by) REFERENCES sys_user (id)
);

CREATE TABLE item_category (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(64) NOT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    enabled TINYINT NOT NULL DEFAULT 1,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (name)
);

CREATE TABLE trade_item (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    seller_id BIGINT NOT NULL,
    category_id BIGINT NOT NULL,
    title VARCHAR(120) NOT NULL,
    description TEXT NOT NULL,
    price DECIMAL(12,2) NOT NULL,
    condition_level VARCHAR(30) NOT NULL,
    trade_method VARCHAR(20) NOT NULL DEFAULT 'MEETUP',
    meetup_location VARCHAR(255),
    contact_visibility VARCHAR(20) NOT NULL DEFAULT 'PARTICIPANTS',
    audit_status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    item_status VARCHAR(20) NOT NULL DEFAULT 'OFF_SHELF',
    audit_version INT NOT NULL DEFAULT 1,
    version INT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (seller_id) REFERENCES sys_user (id),
    FOREIGN KEY (category_id) REFERENCES item_category (id)
);

CREATE TABLE item_image (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    item_id BIGINT NOT NULL,
    url VARCHAR(512) NOT NULL,
    media_type VARCHAR(100),
    file_size BIGINT,
    upload_verified TINYINT NOT NULL DEFAULT 0,
    sort_order INT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (url),
    FOREIGN KEY (item_id) REFERENCES trade_item (id)
);

CREATE TABLE user_favorite (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    item_id BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (user_id, item_id),
    FOREIGN KEY (user_id) REFERENCES sys_user (id),
    FOREIGN KEY (item_id) REFERENCES trade_item (id)
);

CREATE TABLE user_browse_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    item_id BIGINT NOT NULL,
    view_count INT NOT NULL DEFAULT 1,
    last_viewed_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (user_id, item_id),
    FOREIGN KEY (user_id) REFERENCES sys_user (id),
    FOREIGN KEY (item_id) REFERENCES trade_item (id)
);

CREATE TABLE trade_order (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_no VARCHAR(40) NOT NULL,
    item_id BIGINT NOT NULL,
    buyer_id BIGINT NOT NULL,
    seller_id BIGINT NOT NULL,
    trade_method VARCHAR(20) NOT NULL DEFAULT 'MEETUP',
    meetup_location VARCHAR(255),
    shipping_address VARCHAR(512),
    deal_price DECIMAL(12,2) NOT NULL,
    order_status VARCHAR(30) NOT NULL DEFAULT 'PENDING_PAYMENT',
    payment_status VARCHAR(20) NOT NULL DEFAULT 'UNPAID',
    refund_status VARCHAR(20) NOT NULL DEFAULT 'NONE',
    payment_deadline_at DATETIME(6) NOT NULL,
    paid_at DATETIME(6),
    received_at DATETIME(6),
    completed_at DATETIME(6),
    cancelled_at DATETIME(6),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version INT NOT NULL DEFAULT 0,
    UNIQUE (order_no),
    FOREIGN KEY (item_id) REFERENCES trade_item (id),
    FOREIGN KEY (buyer_id) REFERENCES sys_user (id),
    FOREIGN KEY (seller_id) REFERENCES sys_user (id)
);

CREATE TABLE trade_order_item_snapshot (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id BIGINT NOT NULL,
    source_item_id BIGINT NOT NULL,
    title VARCHAR(120) NOT NULL,
    description TEXT NOT NULL,
    price DECIMAL(12,2) NOT NULL,
    condition_level VARCHAR(30) NOT NULL,
    image_urls TEXT,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (order_id),
    FOREIGN KEY (order_id) REFERENCES trade_order (id),
    FOREIGN KEY (source_item_id) REFERENCES trade_item (id)
);

CREATE TABLE trade_payment (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    payment_no VARCHAR(40) NOT NULL,
    order_id BIGINT NOT NULL,
    payer_id BIGINT NOT NULL,
    amount DECIMAL(12,2) NOT NULL,
    channel VARCHAR(20) NOT NULL DEFAULT 'SIMULATED',
    status VARCHAR(20) NOT NULL DEFAULT 'SUCCESS',
    idempotency_key VARCHAR(100) NOT NULL,
    paid_at DATETIME(6),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (payment_no),
    UNIQUE (order_id),
    UNIQUE (idempotency_key),
    FOREIGN KEY (order_id) REFERENCES trade_order (id),
    FOREIGN KEY (payer_id) REFERENCES sys_user (id)
);

CREATE TABLE trade_refund (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    refund_no VARCHAR(40) NOT NULL,
    order_id BIGINT NOT NULL,
    applicant_id BIGINT NOT NULL,
    handler_id BIGINT,
    amount DECIMAL(12,2) NOT NULL,
    reason VARCHAR(500) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'REQUESTED',
    idempotency_key VARCHAR(100) NOT NULL,
    handled_at DATETIME(6),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (refund_no),
    UNIQUE (idempotency_key),
    FOREIGN KEY (order_id) REFERENCES trade_order (id),
    FOREIGN KEY (applicant_id) REFERENCES sys_user (id),
    FOREIGN KEY (handler_id) REFERENCES sys_user (id)
);

CREATE TABLE content_moderation_record (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    target_type VARCHAR(30) NOT NULL,
    target_id BIGINT NOT NULL,
    stage VARCHAR(20) NOT NULL DEFAULT 'MANUAL',
    decision VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    content_version INT NOT NULL,
    reason VARCHAR(2000),
    operator_id BIGINT,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (target_type, target_id, content_version),
    FOREIGN KEY (operator_id) REFERENCES sys_user (id)
);

CREATE TABLE admin_audit_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    operator_id BIGINT NOT NULL,
    target_type VARCHAR(30) NOT NULL,
    target_id BIGINT,
    action VARCHAR(50) NOT NULL,
    result VARCHAR(20) NOT NULL,
    reason VARCHAR(1000),
    request_id VARCHAR(100),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (operator_id) REFERENCES sys_user (id)
);

CREATE INDEX idx_campus_identity_status ON campus_identity_verification (status, created_at);
CREATE INDEX idx_user_identity_status ON user_identity_verification (status, created_at);
CREATE INDEX idx_item_public ON trade_item (audit_status, item_status, category_id, created_at);
CREATE INDEX idx_item_seller ON trade_item (seller_id, item_status, created_at);
CREATE INDEX idx_item_search ON trade_item (title, category_id, price, created_at);
CREATE INDEX idx_browse_user_time ON user_browse_history (user_id, last_viewed_at);
CREATE INDEX idx_order_buyer ON trade_order (buyer_id, order_status, created_at);
CREATE INDEX idx_order_seller ON trade_order (seller_id, order_status, created_at);
CREATE INDEX idx_order_item ON trade_order (item_id, order_status, created_at);
CREATE INDEX idx_order_timeout ON trade_order (order_status, payment_deadline_at);
CREATE INDEX idx_order_refund ON trade_order (refund_status, updated_at);
CREATE INDEX idx_payment_order_status ON trade_payment (order_id, status);
CREATE INDEX idx_refund_order_status ON trade_refund (order_id, status, created_at);
CREATE INDEX idx_moderation_queue ON content_moderation_record (decision, created_at);
CREATE INDEX idx_audit_target ON admin_audit_log (target_type, target_id, created_at);
CREATE INDEX idx_audit_operator ON admin_audit_log (operator_id, created_at);

INSERT INTO item_category (name, sort_order, enabled) VALUES
    ('教材教辅', 10, 1),
    ('数码设备', 20, 1),
    ('生活用品', 30, 1),
    ('社团器材', 40, 1),
    ('其他', 100, 1);
