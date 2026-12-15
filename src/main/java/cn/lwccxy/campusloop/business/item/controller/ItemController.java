package cn.lwccxy.campusloop.business.item.controller;

import cn.lwccxy.campusloop.business.item.domain.dto.ItemCreateRequest;
import cn.lwccxy.campusloop.business.item.domain.dto.ItemQueryRequest;
import cn.lwccxy.campusloop.business.item.domain.dto.ItemUpdateRequest;
import cn.lwccxy.campusloop.business.item.domain.vo.ItemDetailVO;
import cn.lwccxy.campusloop.business.item.domain.vo.ItemListVO;
import cn.lwccxy.campusloop.business.item.service.ItemService;
import cn.lwccxy.campusloop.business.favorite.service.BrowseHistoryService;
import cn.lwccxy.campusloop.common.response.PageResponse;
import cn.lwccxy.campusloop.common.response.Response;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
/** ItemController：HTTP 接口控制器。 */
@RequestMapping("/api/business/items")
@RestController
public class ItemController {
    private final ItemService itemService;
    private final BrowseHistoryService browseHistoryService;

    public ItemController(ItemService itemService, BrowseHistoryService browseHistoryService) {
        this.itemService = itemService;
        this.browseHistoryService = browseHistoryService;
    }
    /** 分页查询公开商品，支持按卖家筛选在售或已售商品。 */

    @GetMapping
    public PageResponse<ItemListVO> page(@Valid ItemQueryRequest request) {
        return itemService.publicPage(request);
    }
    /** 读取资源详情，并由服务层执行对象级访问校验。 */

    @GetMapping("/{id}")
    public Response<ItemDetailVO> detail(@PathVariable long id) {
        ItemDetailVO detail = itemService.publicDetail(id);
        browseHistoryService.recordIfLoggedIn(id);
        return Response.success(detail);
    }
    /** 该方法校验请求和业务前置条件后创建相应数据。 */

    @PostMapping
    public Response<ItemDetailVO> create(@Valid @RequestBody ItemCreateRequest request) {
        return Response.success(itemService.create(request));
    }
    /** 该方法校验权限和当前状态后执行对应业务操作。 */

    @PatchMapping("/{id}")
    public Response<ItemDetailVO> update(@PathVariable long id,
                                         @Valid @RequestBody ItemUpdateRequest request) {
        return Response.success(itemService.update(id, request));
    }
    /** 校验商品所有权后将本人商品下架。 */

    @PostMapping("/{id}/take-off")
    public Response<Void> takeOff(@PathVariable long id) {
        itemService.takeOff(id);
        return Response.success();
    }
    /** 更新下架商品内容并重新提交商品审核。 */

    @PostMapping("/{id}/relist")
    public Response<ItemDetailVO> relist(@PathVariable long id,
                                        @Valid @RequestBody ItemUpdateRequest request) {
        return Response.success(itemService.relist(id, request));
    }
}
