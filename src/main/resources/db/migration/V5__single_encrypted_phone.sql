-- 保留已有手机号密文，只将字段重命名；无需重新加密。
ALTER TABLE sys_user CHANGE COLUMN contact_phone_ciphertext phone VARCHAR(512) NULL;
-- 删除手机号摘要及其索引，用户表只保留一个手机号字段。
ALTER TABLE sys_user DROP COLUMN contact_phone_hash;
