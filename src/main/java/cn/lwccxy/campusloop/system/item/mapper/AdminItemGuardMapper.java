package cn.lwccxy.campusloop.system.item.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

/** 与下单共用商品锁后，使用当前读检查订单，避免REPEATABLE READ旧快照遗漏并发下单。 */
@Mapper
public interface AdminItemGuardMapper {
    @Select(
            "SELECT id FROM trade_order WHERE item_id=#{itemId} AND order_status IN"
                    + " ('PENDING_PAYMENT','WAITING_HANDOVER') LIMIT 1 FOR UPDATE")
    Long findActiveOrderForUpdate(long itemId);
}
