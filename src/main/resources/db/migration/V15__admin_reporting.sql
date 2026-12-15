-- 管理端举报处理。目标使用类型和ID关联，由服务层验证目标存在和访问权限。
CREATE TABLE user_report (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    reporter_id BIGINT NOT NULL,
    target_type VARCHAR(20) NOT NULL,
    target_id BIGINT NOT NULL,
    reason VARCHAR(500) NOT NULL,
    evidence VARCHAR(2000),
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    handle_action VARCHAR(30) NOT NULL DEFAULT 'NONE',
    handle_reason VARCHAR(500),
    handled_by BIGINT,
    handled_at DATETIME(6),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    version INT NOT NULL DEFAULT 0,
    FOREIGN KEY (reporter_id) REFERENCES sys_user(id),
    FOREIGN KEY (handled_by) REFERENCES sys_user(id),
    CHECK (target_type IN ('ITEM','USER','ORDER')),
    CHECK (status IN ('PENDING','RESOLVED','REJECTED')),
    CHECK (handle_action IN ('NONE','OFF_SHELF_ITEM','BAN_USER'))
);
CREATE INDEX idx_report_queue ON user_report(status,created_at,id);
CREATE INDEX idx_report_target ON user_report(reporter_id,target_type,target_id,status);
CREATE INDEX idx_admin_user_status ON sys_user(account_status,created_at,id);
CREATE INDEX idx_admin_order_time ON trade_order(created_at,id);
CREATE INDEX idx_admin_order_paid ON trade_order(paid_at);
CREATE INDEX idx_admin_order_completed ON trade_order(completed_at);
CREATE INDEX idx_admin_order_refunded ON trade_order(refunded_at);
