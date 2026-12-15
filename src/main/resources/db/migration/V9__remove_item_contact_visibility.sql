-- 移除未参与业务权限判断的商品联系方式可见范围。
ALTER TABLE trade_item DROP COLUMN contact_visibility;
