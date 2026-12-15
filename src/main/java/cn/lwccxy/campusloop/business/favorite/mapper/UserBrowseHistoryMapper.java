package cn.lwccxy.campusloop.business.favorite.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import cn.lwccxy.campusloop.business.favorite.domain.entity.UserBrowseHistory;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
/** UserBrowseHistoryMapper：数据访问接口。 */
@Mapper
public interface UserBrowseHistoryMapper extends BaseMapper<UserBrowseHistory> {
    @Select("SELECT COALESCE(SUM(view_count), 0) FROM user_browse_history WHERE item_id = #{itemId}")
    long sumViewCountByItemId(@Param("itemId") long itemId);
}
