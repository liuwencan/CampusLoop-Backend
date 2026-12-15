-- 将历史封禁账号统一为停用，不恢复其登录权限。
UPDATE sys_user
SET account_status = 'DISABLED', updated_at = CURRENT_TIMESTAMP, version = version + 1
WHERE account_status = 'BANNED';

ALTER TABLE sys_user
    MODIFY COLUMN account_status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
    COMMENT '账号状态：ACTIVE正常、DISABLED停用；停用后无法登录，可由管理员恢复';
