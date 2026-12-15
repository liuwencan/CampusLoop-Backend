-- CampusLoop 毕设版：订单（含支付宝沙箱支付、退款信息）及商品快照。
-- MySQL 8.0.16+，依赖已有 sys_user、trade_item；金额单位为元。
-- 当前模型及接口以此为准；已有旧表使用V12迁移，实际数据库尚未自动执行。
--
-- 简化规则：
-- 1. 一单一件商品、全额支付、全额退款，不保留多次支付/退款申请历史。
--    order_no直接作为支付宝out_trade_no；支付和退款金额均使用order_amount，不重复存金额。
-- 2. 仅买家可对已付款且WAITING_HANDOVER的订单取消并直接全额退款，无需卖家审核。
--    面交时买家当场确认完成，卖家在自己的订单页面核实COMPLETED后再交付商品。
--    确认完成后不再支持退款；PROCESSING/FAILED退款未解决前禁止确认完成，失败可重试原退款。
-- 3. refund_no作为支付宝out_request_no，只在首次实际执行退款前生成，执行重试及查询固定复用。
--    退款超时保持PROCESSING，用原请求号查询，不直接判定失败或生成新号重复退款。
--    不新增第二笔退款或覆盖原退款号；已发送到支付宝的退款结果必须先确认。
-- 4. 支付成功以验签通知或后端查单为准，校验应用、收款商家、订单号和金额；重复通知不重复更新。
--    退款成功后订单CLOSED、refund_status=SUCCESS，payment_status仍为PAID，保留曾支付事实。
-- 5. 下单锁商品检查占用，同事务创建订单与快照；支付、退款、确认完成均锁订单或按version条件更新。
--    确认完成与退款互斥，必须在锁定后检查最新状态；买家身份、金额和状态迁移由服务层校验。
--    外部支付/退款调用放在数据库事务外；完成操作同事务将商品标记为售出。
-- 6. 未支付取消或超时先查单/关单，确认后再关闭订单、释放商品；结果未知暂不关闭。
-- 7. 订单商品冗余字段与item_snapshot使用同一份下单数据，创建后不随商品修改；历史图片需保留。
-- 8. 支付宝应用、商家、密钥、网关和回调URL统一放配置。沙箱商家收款，不实现站内卖家分账。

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
