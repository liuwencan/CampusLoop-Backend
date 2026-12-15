package cn.lwccxy.campusloop.business.category.controller;

import cn.lwccxy.campusloop.business.category.domain.vo.CategoryVO;
import cn.lwccxy.campusloop.business.category.service.CategoryService;
import cn.lwccxy.campusloop.common.response.Response;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
/** CategoryController：HTTP 接口控制器。 */
@RequestMapping("/api/business/categories")
@RestController
public class CategoryController {
    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }
    /** 查询当前接口允许访问的资源列表。 */

    @GetMapping
    public Response<List<CategoryVO>> list() {
        return Response.success(categoryService.publicCategories());
    }
}
