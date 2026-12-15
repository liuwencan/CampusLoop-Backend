-- 图片上传先登记为当前用户的待绑定对象，商品保存时再绑定 item_id。
ALTER TABLE item_image MODIFY item_id BIGINT NULL;
ALTER TABLE item_image ADD owner_id BIGINT;
ALTER TABLE item_image ADD CONSTRAINT fk_item_image_owner FOREIGN KEY (owner_id) REFERENCES sys_user (id);
CREATE INDEX idx_item_image_owner ON item_image (owner_id, item_id);
