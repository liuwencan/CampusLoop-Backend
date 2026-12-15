package cn.lwccxy.campusloop.business.favorite.service;

import com.baomidou.mybatisplus.extension.service.IService;
import cn.lwccxy.campusloop.business.favorite.domain.entity.UserBrowseHistory;
import cn.lwccxy.campusloop.business.item.domain.vo.ItemDetailVO;

import java.util.List;
/** BrowseHistoryService：业务服务接口。 */
public interface BrowseHistoryService extends IService<UserBrowseHistory> {
    /** 在用户登录时记录一次商品浏览。
     * @param itemId 商品编号
     */
    void recordIfLoggedIn(long itemId);

    /** 查询当前用户的最近浏览记录。
     * @return 浏览记录对应的商品详情
     */
    List<ItemDetailVO> currentHistory();

    /** 清空当前用户的浏览记录。 */
    void clearCurrent();
}
