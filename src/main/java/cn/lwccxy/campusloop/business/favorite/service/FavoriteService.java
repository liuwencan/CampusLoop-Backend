package cn.lwccxy.campusloop.business.favorite.service;

import com.baomidou.mybatisplus.extension.service.IService;
import cn.lwccxy.campusloop.business.favorite.domain.entity.UserFavorite;
import cn.lwccxy.campusloop.business.item.domain.vo.ItemDetailVO;

import java.util.List;
/** FavoriteService：业务服务接口。 */
public interface FavoriteService extends IService<UserFavorite> {
    /** 收藏指定商品。
     * @param itemId 商品编号
     */
    void add(long itemId);

    /** 取消收藏指定商品。
     * @param itemId 商品编号
     */
    void remove(long itemId);

    /** 查询当前用户的收藏商品。
     * @return 收藏商品详情列表
     */
    List<ItemDetailVO> currentFavorites();
}
