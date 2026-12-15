-- 手机号改为明文保存。已有密文必须先使用原 EncryptionUtils 密钥解密并回写，
-- 检查并处理重复手机号后再执行本迁移；本 SQL 不会自动解密历史数据。
ALTER TABLE sys_user MODIFY COLUMN phone VARCHAR(512) NULL COMMENT '手机号，明文存储';
CREATE UNIQUE INDEX uk_sys_user_phone ON sys_user (phone);
