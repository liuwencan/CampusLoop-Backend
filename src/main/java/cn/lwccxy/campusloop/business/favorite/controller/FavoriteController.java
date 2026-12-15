package cn.lwccxy.campusloop.business.favorite.controller;

import cn.lwccxy.campusloop.business.favorite.service.FavoriteService;
import cn.lwccxy.campusloop.business.item.domain.vo.ItemDetailVO;
import cn.lwccxy.campusloop.common.response.Response;
import org.springframework.web.bind.annotation.*;

import java.util.List;
/** FavoriteController：HTTP 接口控制器。 */
@RequestMapping("/api/business")
@RestController
public class FavoriteController {
    private final FavoriteService favoriteService;

    public FavoriteController(FavoriteService favoriteService) {
        this.favoriteService = favoriteService;
    }
    /** 将指定商品加入当前用户收藏集合。 */

    @PostMapping("/items/{id}/favorites")
    public Response<Void> add(@PathVariable long id) {
        favoriteService.add(id);
        return Response.success();
    }
    /** 从当前用户收藏集合移除指定商品。 */

    @DeleteMapping("/items/{id}/favorites")
    public Response<Void> remove(@PathVariable long id) {
        favoriteService.remove(id);
        return Response.success();
    }
    /** 查询当前登录用户的收藏商品。 */

    @GetMapping("/users/me/favorites")
    public Response<List<ItemDetailVO>> listMine() {
        return Response.success(favoriteService.currentFavorites());
    }
}
