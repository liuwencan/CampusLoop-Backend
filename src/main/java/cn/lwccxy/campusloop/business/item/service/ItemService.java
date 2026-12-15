package cn.lwccxy.campusloop.business.item.service;

import com.baomidou.mybatisplus.extension.service.IService;
import cn.lwccxy.campusloop.business.item.domain.dto.ItemCreateRequest;
import cn.lwccxy.campusloop.business.item.domain.dto.ItemQueryRequest;
import cn.lwccxy.campusloop.business.item.domain.dto.ItemUpdateRequest;
import cn.lwccxy.campusloop.business.item.domain.dto.MyItemQueryRequest;
import cn.lwccxy.campusloop.business.item.domain.entity.TradeItem;
import cn.lwccxy.campusloop.business.item.domain.vo.ItemDetailVO;
import cn.lwccxy.campusloop.business.item.domain.vo.ItemListVO;
import cn.lwccxy.campusloop.business.item.domain.vo.ItemReviewVO;
import cn.lwccxy.campusloop.common.response.PageResponse;

import java.util.List;
/** ItemService：业务服务接口。 */
public interface ItemService extends IService<TradeItem> {
    PageResponse<ItemListVO> publicPage(ItemQueryRequest request);

    ItemDetailVO publicDetail(long id);

    /** 按状态、标题或面交地点查询本人商品，未指定状态时返回全部。 */
    List<ItemDetailVO> myItems(MyItemQueryRequest request);

    ItemDetailVO myItemDetail(long id);

    ItemDetailVO create(ItemCreateRequest request);

    ItemDetailVO update(long id, ItemUpdateRequest request);

    void takeOff(long id);

    ItemDetailVO relist(long id, ItemUpdateRequest request);

    List<ItemReviewVO> pendingReviews();

    ItemReviewVO review(long id, boolean approve, String reason, long operatorId);
}
