-- 将对象键字段迁移为可直接访问的完整 URL。
-- 新安装环境的 V1 已使用新字段名；已有环境按字段存在性执行重命名。
SET @sql = (SELECT IF(
  EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'sys_user' AND column_name = 'avatar_object_key')
  AND NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'sys_user' AND column_name = 'avatar_url'),
  'ALTER TABLE sys_user CHANGE COLUMN avatar_object_key avatar_url VARCHAR(512)',
  'SELECT 1'
));
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(
  EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'campus_identity_verification' AND column_name = 'material_object_key')
  AND NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'campus_identity_verification' AND column_name = 'material_url'),
  'ALTER TABLE campus_identity_verification CHANGE COLUMN material_object_key material_url VARCHAR(512)',
  'SELECT 1'
));
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(
  EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'user_identity_verification' AND column_name = 'material_object_key')
  AND NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'user_identity_verification' AND column_name = 'material_url'),
  'ALTER TABLE user_identity_verification CHANGE COLUMN material_object_key material_url VARCHAR(512)',
  'SELECT 1'
));
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(
  EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'item_image' AND column_name = 'object_key')
  AND NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'item_image' AND column_name = 'url'),
  'ALTER TABLE item_image CHANGE COLUMN object_key url VARCHAR(512) NOT NULL',
  'SELECT 1'
));
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(
  EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'trade_order_item_snapshot' AND column_name = 'image_object_keys')
  AND NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'trade_order_item_snapshot' AND column_name = 'image_urls'),
  'ALTER TABLE trade_order_item_snapshot CHANGE COLUMN image_object_keys image_urls TEXT',
  'SELECT 1'
));
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
