-- 为现有举报表补齐数据库字段注释，保持字段类型、默认值和空值约束不变。
ALTER TABLE user_report
    MODIFY COLUMN id BIGINT NOT NULL AUTO_INCREMENT COMMENT '举报记录ID，自增主键',
    MODIFY COLUMN reporter_id BIGINT NOT NULL COMMENT '举报人用户ID，关联sys_user.id，由当前登录身份确定',
    MODIFY COLUMN target_type VARCHAR(20) NOT NULL COMMENT '举报对象类型：ITEM商品、USER用户、ORDER订单',
    MODIFY COLUMN target_id BIGINT NOT NULL COMMENT '被举报对象ID，根据target_type关联商品、用户或订单',
    MODIFY COLUMN reason VARCHAR(500) NOT NULL COMMENT '用户填写的举报原因，最多500字',
    MODIFY COLUMN status VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT '处理状态：PENDING待处理、RESOLVED已处理、REJECTED已驳回',
    MODIFY COLUMN handle_reason VARCHAR(500) NULL DEFAULT NULL COMMENT '管理员填写的处理意见，最多500字，未处理时为空',
    MODIFY COLUMN handled_at DATETIME(6) NULL DEFAULT NULL COMMENT '举报处理时间，未处理时为空',
    MODIFY COLUMN created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '举报提交时间',
    MODIFY COLUMN updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '举报记录最近修改时间，由应用更新',
    MODIFY COLUMN version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号，防止并发处理覆盖，更新时递增',
    COMMENT = '用户举报及处理记录';
