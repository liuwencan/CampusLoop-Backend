package cn.lwccxy.campusloop.business.favorite.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import cn.lwccxy.campusloop.business.favorite.domain.entity.UserFavorite;
import org.apache.ibatis.annotations.Mapper;
/** UserFavoriteMapper：数据访问接口。 */
@Mapper
public interface UserFavoriteMapper extends BaseMapper<UserFavorite> {
}
