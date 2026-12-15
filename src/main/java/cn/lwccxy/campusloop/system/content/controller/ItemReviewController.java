package cn.lwccxy.campusloop.system.content.controller;

import cn.lwccxy.campusloop.business.identity.domain.dto.ReviewDecisionRequest;
import cn.lwccxy.campusloop.business.item.domain.vo.ItemReviewVO;
import cn.lwccxy.campusloop.business.item.service.ItemService;
import cn.lwccxy.campusloop.common.response.Response;
import cn.lwccxy.campusloop.common.security.CurrentUserContext;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;
/** ItemReviewController：HTTP 接口控制器。 */
@RequestMapping("/api/admin/content-reviews")
@RestController
public class ItemReviewController {
    private final ItemService itemService;
    private final CurrentUserContext currentUser;

    public ItemReviewController(ItemService itemService, CurrentUserContext currentUser) {
        this.itemService = itemService;
        this.currentUser = currentUser;
    }
    /** 查询并返回授权范围内的数据。 */

    @GetMapping
    public Response<List<ItemReviewVO>> pendingItems() {
        return Response.success(itemService.pendingReviews());
    }
    /** 校验权限和状态后批准退款申请。 */

    @PostMapping("/{id}/approve")
    public Response<ItemReviewVO> approve(@PathVariable long id,
                                          @Valid @RequestBody ReviewDecisionRequest request) {
        return Response.success(itemService.review(id, true, request.getReason(), currentUser.requireUserId()));
    }
    /** 校验权限和状态后驳回申请并保存原因。 */

    @PostMapping("/{id}/reject")
    public Response<ItemReviewVO> reject(@PathVariable long id,
                                         @Valid @RequestBody ReviewDecisionRequest request) {
        return Response.success(itemService.review(id, false, request.getReason(), currentUser.requireUserId()));
    }
}
