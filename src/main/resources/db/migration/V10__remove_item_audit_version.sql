-- 商品审核按待审核记录ID处理，商品并发控制继续使用version。
-- 审核记录表保留原有历史数据，轮次编号不再依赖商品字段。
ALTER TABLE trade_item DROP COLUMN audit_version;
