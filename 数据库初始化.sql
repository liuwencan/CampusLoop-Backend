-- CampusLoop 数据库初始化脚本（新项目首次部署执行一次）
-- 执行方式：在 MySQL 客户端中执行本文件；脚本会创建数据库并切换到 campusloop。
SET NAMES utf8mb4;
CREATE DATABASE IF NOT EXISTS campusloop DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE campusloop;

-- CampusLoop 第一阶段核心交易基线。
-- 仅保存业务事实和受控引用，密码、验证码及完整实名材料不进入普通业务表。

CREATE TABLE sys_user (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(64),
    password_hash VARCHAR(255),
    nickname VARCHAR(64),
    avatar_url VARCHAR(512),
    phone VARCHAR(512) COMMENT '手机号，明文存储',
    role VARCHAR(20) NOT NULL DEFAULT 'USER',
    account_status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' COMMENT '账号状态：ACTIVE正常、DISABLED停用；停用后无法登录，可由管理员恢复',
    version INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (username),
    UNIQUE KEY uk_sys_user_phone (phone)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE campus_identity_verification (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    student_number VARCHAR(512) NOT NULL COMMENT '学号，明文存储',
    real_name VARCHAR(1024) NOT NULL COMMENT '真实姓名，明文存储',
    school_name VARCHAR(128) NOT NULL COMMENT '学校名称',
    campus_name VARCHAR(128) NOT NULL COMMENT '校区名称',
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    review_reason VARCHAR(500),
    reviewed_by BIGINT,
    reviewed_at DATETIME,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    version INT NOT NULL DEFAULT 0,
    UNIQUE (user_id),
    FOREIGN KEY (user_id) REFERENCES sys_user (id),
    FOREIGN KEY (reviewed_by) REFERENCES sys_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE user_identity_verification (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    real_name VARCHAR(1024),
    id_number VARCHAR(1024),
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    review_reason VARCHAR(500),
    reviewed_by BIGINT,
    reviewed_at DATETIME,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version INT NOT NULL DEFAULT 0,
    UNIQUE (user_id),
    FOREIGN KEY (user_id) REFERENCES sys_user (id),
    FOREIGN KEY (reviewed_by) REFERENCES sys_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE item_category (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(64) NOT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    enabled TINYINT NOT NULL DEFAULT 1,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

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
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING_REVIEW' COMMENT 'PENDING_REVIEW待审核/ON_SALE在售/REJECTED审核拒绝/OFF_SHELF下架/SOLD已售',
    version INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_item_status CHECK (status IN ('PENDING_REVIEW', 'ON_SALE', 'REJECTED', 'OFF_SHELF', 'SOLD')),
    FOREIGN KEY (seller_id) REFERENCES sys_user (id),
    FOREIGN KEY (category_id) REFERENCES item_category (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE item_image (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    item_id BIGINT NULL,
    owner_id BIGINT,
    url VARCHAR(512) NOT NULL,
    media_type VARCHAR(100),
    file_size BIGINT,
    upload_verified TINYINT NOT NULL DEFAULT 0,
    sort_order INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (url),
    FOREIGN KEY (item_id) REFERENCES trade_item (id),
    FOREIGN KEY (owner_id) REFERENCES sys_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE user_favorite (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    item_id BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (user_id, item_id),
    FOREIGN KEY (user_id) REFERENCES sys_user (id),
    FOREIGN KEY (item_id) REFERENCES trade_item (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE user_browse_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    item_id BIGINT NOT NULL,
    view_count INT NOT NULL DEFAULT 1,
    last_viewed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (user_id, item_id),
    FOREIGN KEY (user_id) REFERENCES sys_user (id),
    FOREIGN KEY (item_id) REFERENCES trade_item (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE trade_order (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '订单ID',
    order_no VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '订单编号，同时作为支付宝out_trade_no',
    item_id BIGINT NOT NULL COMMENT '商品ID',
    item_title VARCHAR(255) NOT NULL COMMENT '下单时商品标题快照',
    item_description TEXT NOT NULL COMMENT '下单时商品描述快照',
    item_image_urls JSON NOT NULL COMMENT '下单时商品图片URL数组，无图片使用空数组',
    item_price DECIMAL(12,2) NOT NULL COMMENT '商品标价快照，可与成交金额不同',
    buyer_id BIGINT NOT NULL COMMENT '买家ID',
    seller_id BIGINT NOT NULL COMMENT '商品卖家ID',
    order_amount DECIMAL(12,2) NOT NULL COMMENT '成交金额，也是全额支付和退款金额',
    meetup_location VARCHAR(255) NOT NULL COMMENT '约定面交地点',
    order_status VARCHAR(30) NOT NULL DEFAULT 'PENDING_PAYMENT'
        COMMENT 'PENDING_PAYMENT待支付/WAITING_HANDOVER待面交/COMPLETED已完成不可退款/CLOSED已关闭',

    -- 支付信息：一单一笔，复用order_no和order_amount。
    payment_status VARCHAR(20) NOT NULL DEFAULT 'UNPAID' COMMENT 'UNPAID未支付/PAID已支付/CLOSED未支付关闭',
    alipay_trade_no VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin COMMENT '支付宝交易号trade_no',
    payment_deadline_at DATETIME NOT NULL COMMENT '支付截止时间，下单后30分钟',
    paid_at DATETIME COMMENT '支付宝确认支付成功时间',

    -- 退款信息：无需审核，买家取消后直接发起全额退款，成功后关闭订单。
    refund_status VARCHAR(20) NOT NULL DEFAULT 'NONE'
        COMMENT 'NONE无退款/PROCESSING退款中或结果未知/FAILED确定失败可重试/SUCCESS退款成功',
    refund_no VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin COMMENT '支付宝out_request_no，实际退款和查询重试固定复用',
    refund_reason VARCHAR(256) COMMENT '买家取消退款原因',
    refunded_at DATETIME COMMENT '支付宝确认退款成功时间',

    completed_at DATETIME COMMENT '买家当场确认完成时间，卖家核实后交付，完成后不可退款',
    closed_at DATETIME COMMENT '订单关闭时间',
    close_reason VARCHAR(255) COMMENT '支付超时、取消或退款成功等关闭原因',
    version INT NOT NULL DEFAULT 0 COMMENT '订单并发更新版本号，服务层检查更新结果',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_order_no (order_no),
    UNIQUE KEY uk_order_alipay_trade (alipay_trade_no),
    UNIQUE KEY uk_order_refund_no (refund_no),
    KEY idx_order_buyer_time (buyer_id, created_at),
    KEY idx_order_seller_time (seller_id, created_at),
    KEY idx_order_item_status (item_id, order_status),
    KEY idx_order_timeout (order_status, payment_deadline_at),
    CONSTRAINT fk_order_item FOREIGN KEY (item_id) REFERENCES trade_item (id),
    CONSTRAINT fk_order_buyer FOREIGN KEY (buyer_id) REFERENCES sys_user (id),
    CONSTRAINT fk_order_seller FOREIGN KEY (seller_id) REFERENCES sys_user (id),
    CONSTRAINT ck_order_amount CHECK (order_amount > 0 AND item_price > 0),
    CONSTRAINT ck_order_item_images CHECK (JSON_TYPE(item_image_urls) = 'ARRAY'),
    CONSTRAINT ck_order_participants CHECK (buyer_id <> seller_id),
    CONSTRAINT ck_order_status CHECK (order_status IN ('PENDING_PAYMENT', 'WAITING_HANDOVER', 'COMPLETED', 'CLOSED')),
    CONSTRAINT ck_order_payment_status CHECK (payment_status IN ('UNPAID', 'PAID', 'CLOSED')),
    CONSTRAINT ck_order_refund_status CHECK (refund_status IN ('NONE', 'PROCESSING', 'FAILED', 'SUCCESS')),
    CONSTRAINT ck_order_completed CHECK (order_status <> 'COMPLETED'
        OR (payment_status = 'PAID' AND refund_status = 'NONE' AND completed_at IS NOT NULL)),
    CONSTRAINT ck_order_refund_pending CHECK (refund_status NOT IN ('PROCESSING', 'FAILED')
        OR (order_status = 'WAITING_HANDOVER' AND payment_status = 'PAID'
            AND completed_at IS NULL AND refund_no IS NOT NULL)),
    CONSTRAINT ck_order_refunded CHECK (refund_status <> 'SUCCESS'
        OR (order_status = 'CLOSED' AND payment_status = 'PAID' AND refund_no IS NOT NULL
            AND refunded_at IS NOT NULL AND closed_at IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='校内面交订单，内含支付宝支付及退款信息';

CREATE TABLE item_snapshot (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '快照ID',
    order_id BIGINT NOT NULL COMMENT '所属订单，一单一份快照',
    title VARCHAR(255) NOT NULL COMMENT '商品标题快照',
    description TEXT NOT NULL COMMENT '商品描述快照',
    price DECIMAL(12,2) NOT NULL COMMENT '商品标价快照，可与订单成交金额不同',
    category_name VARCHAR(120) NOT NULL COMMENT '分类名称快照',
    condition_level VARCHAR(30) NOT NULL COMMENT '商品成色快照',
    image_urls JSON NOT NULL COMMENT '图片URL数组，无图片使用空数组',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_snapshot_order (order_id),
    CONSTRAINT fk_snapshot_order FOREIGN KEY (order_id) REFERENCES trade_order (id),
    CONSTRAINT ck_snapshot_price CHECK (price > 0),
    CONSTRAINT ck_snapshot_images CHECK (JSON_TYPE(image_urls) = 'ARRAY')
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='下单时商品快照，创建后不修改';

CREATE TABLE content_moderation_record (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    target_type VARCHAR(30) NOT NULL,
    target_id BIGINT NOT NULL,
    stage VARCHAR(20) NOT NULL DEFAULT 'MANUAL',
    decision VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    content_version INT NOT NULL,
    reason VARCHAR(2000),
    operator_id BIGINT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (target_type, target_id, content_version),
    FOREIGN KEY (operator_id) REFERENCES sys_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE admin_audit_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    operator_id BIGINT NOT NULL,
    target_type VARCHAR(30) NOT NULL,
    target_id BIGINT,
    action VARCHAR(50) NOT NULL,
    result VARCHAR(20) NOT NULL,
    reason VARCHAR(1000),
    request_id VARCHAR(100),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (operator_id) REFERENCES sys_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_campus_identity_status ON campus_identity_verification (status, created_at);
CREATE INDEX idx_user_identity_status ON user_identity_verification (status, created_at);
CREATE INDEX idx_item_public ON trade_item (status, category_id, created_at);
CREATE INDEX idx_item_seller ON trade_item (seller_id, status, created_at);
CREATE INDEX idx_item_search ON trade_item (title, category_id, price, created_at);
CREATE INDEX idx_browse_user_time ON user_browse_history (user_id, last_viewed_at);
CREATE INDEX idx_moderation_queue ON content_moderation_record (decision, created_at);
CREATE INDEX idx_audit_target ON admin_audit_log (target_type, target_id, created_at);
CREATE INDEX idx_audit_operator ON admin_audit_log (operator_id, created_at);

INSERT INTO item_category (name, sort_order, enabled) VALUES
    ('教材教辅', 10, 1),
    ('数码设备', 20, 1),
    ('生活用品', 30, 1),
    ('社团器材', 40, 1),
    ('其他', 100, 1);


-- 图片对象归属字段：上传后先绑定用户，保存商品时再绑定商品。
CREATE INDEX idx_item_image_owner ON item_image (owner_id, item_id);


-- 订单双方取消确认字段。
-- 初始化完成。

SET NAMES utf8mb4;

-- 管理端举报处理。目标使用类型和ID关联，由服务层验证目标存在和访问权限。
CREATE TABLE user_report (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '举报记录ID，自增主键',
    reporter_id BIGINT NOT NULL COMMENT '举报人用户ID，关联sys_user.id，由当前登录身份确定',
    target_type VARCHAR(20) NOT NULL COMMENT '举报对象类型：ITEM商品、USER用户、ORDER订单',
    target_id BIGINT NOT NULL COMMENT '被举报对象ID，根据target_type关联商品、用户或订单',
    reason VARCHAR(500) NOT NULL COMMENT '用户填写的举报原因，最多500字',
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT '处理状态：PENDING待处理、RESOLVED已处理、REJECTED已驳回',
    handle_reason VARCHAR(500) COMMENT '管理员填写的处理意见，最多500字，未处理时为空',
    handled_at DATETIME(6) COMMENT '举报处理时间，未处理时为空',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '举报提交时间',
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '举报记录最近修改时间，由应用更新',
    version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号，防止并发处理覆盖，更新时递增',
    FOREIGN KEY (reporter_id) REFERENCES sys_user(id),
    CHECK (target_type IN ('ITEM','USER','ORDER')),
    CHECK (status IN ('PENDING','RESOLVED','REJECTED'))
) COMMENT='用户举报及处理记录';
CREATE INDEX idx_report_queue ON user_report(status,created_at,id);
CREATE INDEX idx_report_target ON user_report(reporter_id,target_type,target_id,status);
CREATE INDEX idx_admin_user_status ON sys_user(account_status,created_at,id);
CREATE INDEX idx_admin_order_time ON trade_order(created_at,id);
CREATE INDEX idx_admin_order_paid ON trade_order(paid_at);
CREATE INDEX idx_admin_order_completed ON trade_order(completed_at);
CREATE INDEX idx_admin_order_refunded ON trade_order(refunded_at);
