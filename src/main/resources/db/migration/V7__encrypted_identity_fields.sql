-- 仅重命名已有密文字段，保留原密文；继续使用同一 EncryptionUtils 密钥。
ALTER TABLE user_identity_verification CHANGE COLUMN real_name_ciphertext real_name VARCHAR(1024) NULL;
ALTER TABLE user_identity_verification CHANGE COLUMN id_number_ciphertext id_number VARCHAR(1024) NULL;
-- 删除摘要字段时，一并删除该单列唯一索引；不对随机 IV 密文建立唯一索引。
ALTER TABLE user_identity_verification DROP COLUMN id_number_hash;
ALTER TABLE user_identity_verification DROP COLUMN id_number_last_four;
ALTER TABLE user_identity_verification DROP COLUMN material_url;
