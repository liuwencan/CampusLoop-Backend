-- 订单支付退款合并到订单，业务快照统一为item_snapshot。MySQL 8.0.16+。
-- 保留全部旧表为*_legacy，迁移历史订单及快照，不删除旧支付、退款事实。
-- 旧SIMULATED支付不是支付宝交易，迁移后alipay_trade_no为空，不调用真实渠道退款。
RENAME TABLE trade_order TO trade_order_legacy,
    trade_order_item_snapshot TO trade_order_item_snapshot_legacy,
    trade_payment TO trade_payment_legacy,
    trade_refund TO trade_refund_legacy;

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

-- 旧模型允许完成前多种中间状态，新模型统一为待面交。
INSERT INTO trade_order (
    id, order_no, item_id, item_title, item_description, item_image_urls, item_price,
    buyer_id, seller_id, order_amount, meetup_location, order_status, payment_status,
    payment_deadline_at, paid_at, refund_status, refund_no, refund_reason, refunded_at,
    completed_at, closed_at, close_reason, version, created_at, updated_at
)
SELECT o.id, o.order_no, o.item_id,
    COALESCE(s.title, i.title), COALESCE(s.description, i.description),
    CASE WHEN JSON_VALID(s.image_urls) AND JSON_TYPE(CAST(s.image_urls AS JSON)) = 'ARRAY'
        THEN CAST(s.image_urls AS JSON)
        WHEN s.image_urls IS NULL OR s.image_urls = '' THEN JSON_ARRAY()
        ELSE CAST(CONCAT('[', REPLACE(JSON_QUOTE(s.image_urls), ',', '","'), ']') AS JSON) END,
    COALESCE(s.price, i.price), o.buyer_id, o.seller_id, o.deal_price,
    COALESCE(NULLIF(o.meetup_location, ''), i.meetup_location, '双方约定'),
    CASE WHEN o.payment_status = 'PAID' AND o.refund_status = 'REFUNDED' THEN 'CLOSED'
         WHEN o.order_status = 'COMPLETED' THEN 'COMPLETED'
         WHEN o.payment_status = 'PAID' THEN 'WAITING_HANDOVER'
         WHEN o.order_status = 'PENDING_PAYMENT' THEN 'PENDING_PAYMENT' ELSE 'CLOSED' END,
    CASE WHEN o.payment_status = 'PAID' THEN 'PAID'
         WHEN o.order_status = 'PENDING_PAYMENT' THEN 'UNPAID' ELSE 'CLOSED' END,
    o.payment_deadline_at,
    CASE WHEN o.payment_status = 'PAID' THEN COALESCE(o.paid_at, o.updated_at) ELSE NULL END,
    CASE WHEN o.payment_status = 'PAID' AND o.refund_status = 'REFUNDED' THEN 'SUCCESS' ELSE 'NONE' END,
    CASE WHEN o.payment_status = 'PAID' AND o.refund_status = 'REFUNDED' THEN CONCAT('REFUND_', o.order_no) ELSE NULL END,
    CASE WHEN o.refund_status = 'REFUNDED' THEN '旧模拟退款已完成' ELSE NULL END,
    CASE WHEN o.payment_status = 'PAID' AND o.refund_status = 'REFUNDED' THEN o.updated_at ELSE NULL END,
    CASE WHEN o.order_status = 'COMPLETED' AND o.refund_status <> 'REFUNDED'
         THEN COALESCE(o.completed_at, o.updated_at) ELSE NULL END,
    CASE WHEN (o.payment_status = 'PAID' AND o.refund_status = 'REFUNDED')
                   OR (o.payment_status <> 'PAID' AND o.order_status <> 'PENDING_PAYMENT')
         THEN COALESCE(o.cancelled_at, o.updated_at) ELSE NULL END,
    CASE WHEN o.payment_status = 'PAID' AND o.refund_status = 'REFUNDED' THEN '旧模拟退款已完成'
         WHEN o.payment_status <> 'PAID' AND o.order_status <> 'PENDING_PAYMENT' THEN '旧订单已关闭' ELSE NULL END,
    o.version, o.created_at, o.updated_at
FROM trade_order_legacy o
JOIN trade_item i ON i.id = o.item_id
LEFT JOIN trade_order_item_snapshot_legacy s ON s.order_id = o.id;

INSERT INTO item_snapshot (order_id, title, description, price, category_name, condition_level, image_urls, created_at)
SELECT o.id, o.item_title, o.item_description, o.item_price, c.name,
       COALESCE(s.condition_level, i.condition_level), o.item_image_urls, COALESCE(s.created_at, o.created_at)
FROM trade_order o
JOIN trade_item i ON i.id = o.item_id
JOIN item_category c ON c.id = i.category_id
LEFT JOIN trade_order_item_snapshot_legacy s ON s.order_id = o.id;

-- 商品与迁移后的订单终态对齐。
UPDATE trade_item i SET status = 'SOLD'
WHERE EXISTS (SELECT 1 FROM trade_order o WHERE o.item_id = i.id AND o.order_status = 'COMPLETED');
