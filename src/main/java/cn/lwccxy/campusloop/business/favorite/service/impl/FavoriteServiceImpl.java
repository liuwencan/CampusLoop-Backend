package cn.lwccxy.campusloop.business.favorite.service.impl;

import cn.lwccxy.campusloop.business.favorite.domain.entity.UserFavorite;
import cn.lwccxy.campusloop.business.favorite.mapper.UserFavoriteMapper;
import cn.lwccxy.campusloop.business.favorite.service.FavoriteService;
import cn.lwccxy.campusloop.business.item.domain.vo.ItemDetailVO;
import cn.lwccxy.campusloop.business.item.service.ItemService;
import cn.lwccxy.campusloop.common.security.CurrentUserContext;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
/** FavoriteServiceImpl：业务服务实现。 */
@Service
public class FavoriteServiceImpl extends ServiceImpl<UserFavoriteMapper, UserFavorite>
        implements FavoriteService {
    private final CurrentUserContext currentUser;
    private final ItemService itemService;

    public FavoriteServiceImpl(CurrentUserContext currentUser, ItemService itemService) {
        this.currentUser = currentUser;
        this.itemService = itemService;
    }
    /** 将指定商品加入当前用户收藏集合。 */

    @Override
    @Transactional
    public void add(long itemId) {
        long userId = currentUser.requireUserId();
        itemService.publicDetail(itemId);
        if (lambdaQuery().eq(UserFavorite::getUserId, userId)
                .eq(UserFavorite::getItemId, itemId).exists()) return;
        UserFavorite favorite = new UserFavorite();
        favorite.setUserId(userId);
        favorite.setItemId(itemId);
        try {
            save(favorite);
        } catch (DuplicateKeyException ignored) {
            // Concurrent duplicate insert is equivalent to an already saved favorite.
        }
    }
    /** 从当前用户收藏集合移除指定商品。 */

    @Override
    @Transactional
    public void remove(long itemId) {
        lambdaUpdate().eq(UserFavorite::getUserId, currentUser.requireUserId())
                .eq(UserFavorite::getItemId, itemId).remove();
    }
    /** 查询当前用户收藏的商品。 */

    @Override
    public List<ItemDetailVO> currentFavorites() {
        long userId = currentUser.requireUserId();
        return lambdaQuery().eq(UserFavorite::getUserId, userId)
                .orderByDesc(UserFavorite::getCreatedAt).list().stream()
                .map(UserFavorite::getItemId)
                .map(id -> {
                    try {
                        return itemService.publicDetail(id);
                    } catch (cn.lwccxy.campusloop.common.exception.BizException ignored) {
                        return null;
                    }
                })
                .filter(java.util.Objects::nonNull)
                .toList();
    }
}
