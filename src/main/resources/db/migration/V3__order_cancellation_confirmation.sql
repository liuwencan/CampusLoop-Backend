ALTER TABLE trade_order ADD cancel_requested_by BIGINT;
ALTER TABLE trade_order ADD cancel_requested_at DATETIME(6);
ALTER TABLE trade_order ADD cancel_confirmed_by BIGINT;
ALTER TABLE trade_order ADD CONSTRAINT fk_order_cancel_requester FOREIGN KEY (cancel_requested_by) REFERENCES sys_user (id);
ALTER TABLE trade_order ADD CONSTRAINT fk_order_cancel_confirmer FOREIGN KEY (cancel_confirmed_by) REFERENCES sys_user (id);
