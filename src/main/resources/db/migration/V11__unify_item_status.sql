-- 合并商品审核及销售状态。审核记录decision保持原有PENDING/APPROVED/REJECTED含义。
ALTER TABLE trade_item ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'PENDING_REVIEW';

-- 旧实现确认收货就标记已售；这类仍未完成的订单恢复在售状态，但继续由订单占用禁止操作。
-- 其他已售优先，避免旧的异常组合使已售商品重新公开。
UPDATE trade_item SET status = CASE
    WHEN item_status = 'SOLD' AND EXISTS (
        SELECT 1 FROM trade_order WHERE trade_order.item_id = trade_item.id AND order_status = 'RECEIVED'
    ) THEN 'ON_SALE'
    WHEN item_status = 'SOLD' THEN 'SOLD'
    WHEN audit_status = 'PENDING' THEN 'PENDING_REVIEW'
    WHEN audit_status = 'REJECTED' THEN 'REJECTED'
    WHEN audit_status = 'APPROVED' AND item_status = 'ON_SALE' THEN 'ON_SALE'
    ELSE 'OFF_SHELF'
END;

-- seller_id外键可能依赖旧组合索引，先建替代索引再删除旧索引。
CREATE INDEX idx_item_seller_migration ON trade_item (seller_id, status, created_at);
DROP INDEX idx_item_public ON trade_item;
DROP INDEX idx_item_seller ON trade_item;
ALTER TABLE trade_item DROP COLUMN audit_status;
ALTER TABLE trade_item DROP COLUMN item_status;
ALTER TABLE trade_item ADD CONSTRAINT ck_item_status
    CHECK (status IN ('PENDING_REVIEW', 'ON_SALE', 'REJECTED', 'OFF_SHELF', 'SOLD'));
CREATE INDEX idx_item_public ON trade_item (status, category_id, created_at);
CREATE INDEX idx_item_seller ON trade_item (seller_id, status, created_at);
DROP INDEX idx_item_seller_migration ON trade_item;
