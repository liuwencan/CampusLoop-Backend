-- 商品统一状态设计，依赖sys_user、item_category；新建表使用，已有表执行V11迁移。
-- PENDING_REVIEW待审核 -> ON_SALE在售 / REJECTED拒绝。
-- ON_SALE -> OFF_SHELF下架 / PENDING_REVIEW修改重审 / SOLD交易完成。
-- OFF_SHELF、REJECTED -> PENDING_REVIEW重新提交；SOLD为终态。
-- 待审核不允许修改；进行中订单禁止修改、下架；公开查询及下单仅允许ON_SALE。
-- 订单占用通过订单表判断，不另设商品锁定状态。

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
CREATE INDEX idx_item_public ON trade_item (status, category_id, created_at);
CREATE INDEX idx_item_seller ON trade_item (seller_id, status, created_at);
CREATE INDEX idx_item_search ON trade_item (title, category_id, price, created_at);
