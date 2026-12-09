package cn.lwccxy.campusloop.system.category.controller;

import cn.lwccxy.campusloop.business.category.domain.dto.CategoryUpsertRequest;
import cn.lwccxy.campusloop.business.category.domain.vo.CategoryVO;
import cn.lwccxy.campusloop.business.category.service.CategoryService;
import cn.lwccxy.campusloop.common.response.Response;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;
/** AdminCategoryController：HTTP 接口控制器。 */
@RequestMapping("/api/admin/categories")
@RestController
public class AdminCategoryController {
    private final CategoryService categoryService;

    public AdminCategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }
    /** 查询当前接口允许访问的资源列表。 */

    @GetMapping
    public Response<List<CategoryVO>> list() {
        return Response.success(categoryService.adminCategories());
    }
    /** 该方法校验请求和业务前置条件后创建相应数据。 */

    @PostMapping
    public Response<CategoryVO> create(@Valid @RequestBody CategoryUpsertRequest request) {
        return Response.success(categoryService.create(request));
    }
    /** 删除指定图片对象。 */

    @PutMapping("/{id}")
    public Response<CategoryVO> update(@PathVariable long id,
                                       @Valid @RequestBody CategoryUpsertRequest request) {
        return Response.success(categoryService.update(id, request));
    }
    /** 该方法校验权限和当前状态后执行对应业务操作。 */

    @DeleteMapping("/{id}")
    public Response<Void> delete(@PathVariable long id) {
        categoryService.delete(id);
        return Response.success();
    }
}
