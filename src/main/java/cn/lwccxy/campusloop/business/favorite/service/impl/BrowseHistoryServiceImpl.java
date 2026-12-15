package cn.lwccxy.campusloop.business.favorite.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import cn.lwccxy.campusloop.business.favorite.domain.entity.UserBrowseHistory;
import cn.lwccxy.campusloop.business.favorite.mapper.UserBrowseHistoryMapper;
import cn.lwccxy.campusloop.business.favorite.service.BrowseHistoryService;
import cn.lwccxy.campusloop.business.item.domain.vo.ItemDetailVO;
import cn.lwccxy.campusloop.business.item.service.ItemService;
import cn.lwccxy.campusloop.common.security.CurrentUserContext;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
/** BrowseHistoryServiceImpl：业务服务实现。 */
@Service
public class BrowseHistoryServiceImpl extends ServiceImpl<UserBrowseHistoryMapper, UserBrowseHistory>
        implements BrowseHistoryService {
    private static final int MAX_HISTORY = 200;
    private final CurrentUserContext currentUser;
    private final ItemService itemService;

    public BrowseHistoryServiceImpl(CurrentUserContext currentUser, ItemService itemService) {
        this.currentUser = currentUser;
        this.itemService = itemService;
    }
    /** 仅在用户已登录时记录本次商品浏览。 */

    @Override
    @Transactional
    public void recordIfLoggedIn(long itemId) {
        if (!StpUtil.isLogin()) return;
        long userId = currentUser.requireUserId();
        UserBrowseHistory history = lambdaQuery().eq(UserBrowseHistory::getUserId, userId)
                .eq(UserBrowseHistory::getItemId, itemId).one();
        if (history == null) {
            history = new UserBrowseHistory();
            history.setUserId(userId);
            history.setItemId(itemId);
            history.setViewCount(1);
            history.setLastViewedAt(LocalDateTime.now());
            save(history);
        } else {
            history.setViewCount(history.getViewCount() + 1);
            history.setLastViewedAt(LocalDateTime.now());
            updateById(history);
        }
        long count = lambdaQuery().eq(UserBrowseHistory::getUserId, userId).count();
        if (count > MAX_HISTORY) {
            List<UserBrowseHistory> overflow = lambdaQuery().eq(UserBrowseHistory::getUserId, userId)
                    .orderByAsc(UserBrowseHistory::getLastViewedAt).list();
            removeByIds(overflow.subList(0, (int) (count - MAX_HISTORY)).stream()
                    .map(UserBrowseHistory::getId).toList());
        }
    }
    /** 查询当前用户最近浏览记录。 */

    @Override
    public List<ItemDetailVO> currentHistory() {
        return lambdaQuery().eq(UserBrowseHistory::getUserId, currentUser.requireUserId())
                .orderByDesc(UserBrowseHistory::getLastViewedAt).list().stream()
                .map(UserBrowseHistory::getItemId).map(id -> {
                    try {
                        return itemService.publicDetail(id);
                    } catch (cn.lwccxy.campusloop.common.exception.BizException ignored) {
                        return null;
                    }
                }).filter(java.util.Objects::nonNull).toList();
    }
    /** 删除当前登录用户的全部浏览历史。 */

    @Override
    @Transactional
    public void clearCurrent() {
        lambdaUpdate().eq(UserBrowseHistory::getUserId, currentUser.requireUserId()).remove();
    }
}
