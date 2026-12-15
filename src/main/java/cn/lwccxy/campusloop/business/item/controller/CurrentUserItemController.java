package cn.lwccxy.campusloop.business.item.controller;

import cn.lwccxy.campusloop.business.item.domain.dto.MyItemQueryRequest;
import cn.lwccxy.campusloop.business.item.domain.vo.ItemDetailVO;
import cn.lwccxy.campusloop.business.item.service.ItemService;
import cn.lwccxy.campusloop.common.response.Response;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 登录用户的商品管理查询，与公开市场的可见性规则分离。 */
@RestController
@RequestMapping("/api/business/users/me/items")
public class CurrentUserItemController {
    private final ItemService itemService;

    public CurrentUserItemController(ItemService itemService) {
        this.itemService = itemService;
    }

    @GetMapping
    public Response<List<ItemDetailVO>> list(@Valid MyItemQueryRequest request) {
        return Response.success(itemService.myItems(request));
    }

    @GetMapping("/{id}")
    public Response<ItemDetailVO> detail(@PathVariable long id) {
        return Response.success(itemService.myItemDetail(id));
    }
}
