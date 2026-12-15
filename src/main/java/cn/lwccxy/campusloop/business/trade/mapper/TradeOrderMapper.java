package cn.lwccxy.campusloop.business.trade.mapper;

import cn.lwccxy.campusloop.business.trade.domain.entity.TradeOrder;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;

@Mapper
public interface TradeOrderMapper extends BaseMapper<TradeOrder> {
    @Select("SELECT * FROM trade_order WHERE id = #{id} FOR UPDATE")
    @ResultMap("mybatis-plus_TradeOrder")
    TradeOrder selectForUpdate(Long id);

    @Select("SELECT COUNT(*) FROM trade_order WHERE item_id = #{itemId} "
            + "AND order_status IN ('PENDING_PAYMENT', 'WAITING_HANDOVER')")
    long countActiveOrdersForItem(Long itemId);
}
