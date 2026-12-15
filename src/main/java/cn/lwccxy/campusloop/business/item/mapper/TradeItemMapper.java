package cn.lwccxy.campusloop.business.item.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import cn.lwccxy.campusloop.business.item.domain.entity.TradeItem;
import org.apache.ibatis.annotations.MapKey;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/** TradeItemMapper：数据访问接口。 */
@Mapper
public interface TradeItemMapper extends BaseMapper<TradeItem> {
    /** 锁定商品行并读取最新商品数据。 */
    @Select("SELECT * FROM trade_item WHERE id = #{id} FOR UPDATE")
    TradeItem selectForUpdate(Long id);

    record ItemCounts(long itemId, long viewCount, long favoriteCount) {}

    /** 分别统计当前页商品的浏览和收藏，避免两张明细表直接关联导致重复计数。 */
    @MapKey("itemId")
    @Select("""
            <script>
            SELECT i.id AS item_id,
                   (SELECT COALESCE(SUM(h.view_count), 0) FROM user_browse_history h WHERE h.item_id = i.id) AS view_count,
                   (SELECT COUNT(*) FROM user_favorite f WHERE f.item_id = i.id) AS favorite_count
            FROM trade_item i
            WHERE i.id IN
            <foreach collection="itemIds" item="id" open="(" separator="," close=")">#{id}</foreach>
            </script>
            """)
    Map<Long, ItemCounts> selectCountsByItemIds(@Param("itemIds") List<Long> itemIds);
}
