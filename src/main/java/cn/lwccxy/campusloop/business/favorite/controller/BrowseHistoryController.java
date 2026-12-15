package cn.lwccxy.campusloop.business.favorite.controller;

import cn.lwccxy.campusloop.business.favorite.service.BrowseHistoryService;
import cn.lwccxy.campusloop.business.item.domain.vo.ItemDetailVO;
import cn.lwccxy.campusloop.common.response.Response;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
/** BrowseHistoryController：HTTP 接口控制器。 */
@RequestMapping("/api/business/users/me/browse-history")
@RestController
public class BrowseHistoryController {
    private final BrowseHistoryService historyService;

    public BrowseHistoryController(BrowseHistoryService historyService) {
        this.historyService = historyService;
    }
    /** 查询当前接口允许访问的资源列表。 */

    @GetMapping
    public Response<List<ItemDetailVO>> list() {
        return Response.success(historyService.currentHistory());
    }
    /** 清除当前登录用户的浏览记录。 */

    @DeleteMapping
    public Response<Void> clear() {
        historyService.clearCurrent();
        return Response.success();
    }
}
