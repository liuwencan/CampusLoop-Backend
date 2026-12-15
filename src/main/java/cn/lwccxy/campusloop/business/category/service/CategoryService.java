package cn.lwccxy.campusloop.business.category.service;

import com.baomidou.mybatisplus.extension.service.IService;
import cn.lwccxy.campusloop.business.category.domain.dto.CategoryUpsertRequest;
import cn.lwccxy.campusloop.business.category.domain.entity.ItemCategory;
import cn.lwccxy.campusloop.business.category.domain.vo.CategoryVO;

import java.util.List;
/** CategoryService：业务服务接口。 */
public interface CategoryService extends IService<ItemCategory> {
    /** 查询启用的公开分类。
     * @return 按显示顺序排列的分类列表
     */
    List<CategoryVO> publicCategories();

    /** 查询后台维护使用的全部分类。
     * @return 按显示顺序排列的分类列表
     */
    List<CategoryVO> adminCategories();

    /** 创建分类。
     * @param request 分类名称和排序请求
     * @return 创建后的分类
     */
    CategoryVO create(CategoryUpsertRequest request);

    /** 更新分类。
     * @param id 分类编号
     * @param request 分类更新内容
     * @return 更新后的分类
     */
    CategoryVO update(long id, CategoryUpsertRequest request);

    /** 删除未被商品引用的分类。
     * @param id 分类编号
     */
    void delete(long id);
}
