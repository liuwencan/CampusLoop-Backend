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
