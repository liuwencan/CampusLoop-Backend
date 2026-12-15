-- 校内面交版订单表设计，适用于 MySQL 8.0.16+。
-- 新建表使用；依赖已存在的 sys_user、trade_item。
-- 此文件不作为 Flyway 迁移执行，现有订单业务代码尚未适配此设计。
CREATE TABLE trade_order (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '订单主键',
    order_no VARCHAR(40) NOT NULL COMMENT '订单编号',
    item_id BIGINT NOT NULL COMMENT '关联商品ID',
    buyer_id BIGINT NOT NULL COMMENT '买家ID',
    seller_id BIGINT NOT NULL COMMENT '卖家ID',

    trade_method VARCHAR(20) NOT NULL DEFAULT 'MEETUP' COMMENT '固定为校内面交',
    meetup_location VARCHAR(255) NOT NULL COMMENT '本次订单约定的面交地点',
    deal_price DECIMAL(12,2) NOT NULL COMMENT '下单时确定的成交金额',

    order_status VARCHAR(30) NOT NULL DEFAULT 'PENDING_PAYMENT'
        COMMENT 'PENDING_PAYMENT待支付/WAITING_HANDOVER待面交/COMPLETED已完成/CLOSED已关闭',
    payment_status VARCHAR(20) NOT NULL DEFAULT 'UNPAID'
        COMMENT 'UNPAID未支付/PAID已支付/PAYMENT_FAILED支付失败/CLOSED支付入口关闭',
    refund_status VARCHAR(20) NOT NULL DEFAULT 'NONE'
        COMMENT 'NONE无退款/REQUESTED待审核/APPROVED已批准/PROCESSING退款中/REFUNDED已退款/REJECTED已拒绝',

    payment_deadline_at DATETIME(6) NOT NULL COMMENT '支付截止时间，下单后30分钟',
    paid_at DATETIME(6) COMMENT '支付成功时间',
    completed_at DATETIME(6) COMMENT '买家确认收货并完成订单的时间',
    closed_at DATETIME(6) COMMENT '订单关闭时间',
    close_reason VARCHAR(40)
        COMMENT '关闭原因：PAYMENT_TIMEOUT/BUYER_CANCELLED/SELLER_CANCELLED/MUTUAL_CANCELLED',

    cancel_status VARCHAR(20) NOT NULL DEFAULT 'NONE'
        COMMENT 'NONE无取消申请/REQUESTED待确认/CONFIRMED已同意/REJECTED已拒绝',
    cancel_requested_by BIGINT COMMENT '当前或最近一次取消申请的发起人',
    cancel_requested_at DATETIME(6) COMMENT '取消申请时间',
    cancel_confirmed_by BIGINT COMMENT '同意取消的另一方；拒绝或重新申请时清空',

    version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),

    UNIQUE KEY uk_order_no (order_no),
    KEY idx_order_buyer (buyer_id, order_status, created_at),
    KEY idx_order_seller (seller_id, order_status, created_at),
    KEY idx_order_item (item_id, order_status, created_at),
    KEY idx_order_timeout (order_status, payment_deadline_at),
    KEY idx_order_refund (refund_status, updated_at),

    CONSTRAINT fk_order_item FOREIGN KEY (item_id) REFERENCES trade_item (id),
    CONSTRAINT fk_order_buyer FOREIGN KEY (buyer_id) REFERENCES sys_user (id),
    CONSTRAINT fk_order_seller FOREIGN KEY (seller_id) REFERENCES sys_user (id),
    CONSTRAINT fk_order_cancel_requester FOREIGN KEY (cancel_requested_by) REFERENCES sys_user (id),
    CONSTRAINT fk_order_cancel_confirmer FOREIGN KEY (cancel_confirmed_by) REFERENCES sys_user (id),
    CONSTRAINT ck_order_participants CHECK (buyer_id <> seller_id),
    CONSTRAINT ck_order_price CHECK (deal_price > 0),
    CONSTRAINT ck_order_method CHECK (trade_method = 'MEETUP'),
    CONSTRAINT ck_order_status CHECK (order_status IN (
        'PENDING_PAYMENT', 'WAITING_HANDOVER', 'COMPLETED', 'CLOSED')),
    CONSTRAINT ck_order_cancel_status CHECK (cancel_status IN (
        'NONE', 'REQUESTED', 'CONFIRMED', 'REJECTED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
