package cn.lwccxy.campusloop.business.category.service.impl;

import cn.lwccxy.campusloop.business.category.domain.dto.CategoryUpsertRequest;
import cn.lwccxy.campusloop.business.category.domain.entity.ItemCategory;
import cn.lwccxy.campusloop.business.category.domain.vo.CategoryVO;
import cn.lwccxy.campusloop.business.category.mapper.ItemCategoryMapper;
import cn.lwccxy.campusloop.business.category.service.CategoryService;
import cn.lwccxy.campusloop.common.exception.BizException;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
/** CategoryServiceImpl：业务服务实现。 */
@Service
public class CategoryServiceImpl extends ServiceImpl<ItemCategoryMapper, ItemCategory>
        implements CategoryService {
    private final JdbcTemplate jdbcTemplate;

    public CategoryServiceImpl(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }
    /** 该方法查询并返回当前权限范围内的数据。 */
    @Override
    public List<CategoryVO> publicCategories() {
        return lambdaQuery().eq(ItemCategory::getEnabled, 1)
                .orderByAsc(ItemCategory::getSortOrder).orderByAsc(ItemCategory::getId)
                .list().stream().map(this::toVO).toList();
    }
    /** 该方法查询并返回当前权限范围内的数据。 */

    @Override
    public List<CategoryVO> adminCategories() {
        return lambdaQuery().orderByAsc(ItemCategory::getSortOrder)
                .orderByAsc(ItemCategory::getId).list().stream().map(this::toVO).toList();
    }
    /** 该方法校验请求和业务前置条件后创建相应数据。 */

    @Override
    @Transactional
    public CategoryVO create(CategoryUpsertRequest request) {
        ItemCategory category = new ItemCategory();
        category.setName(request.getName().trim());
        category.setSortOrder(request.getSortOrder());
        category.setEnabled(request.getEnabled() ? 1 : 0);
        try {
            save(category);
        } catch (DuplicateKeyException ex) {
            throw new BizException("CATEGORY_NAME_CONFLICT", "分类名称已存在");
        }
        return toVO(category);
    }
    /** 删除指定图片对象。 */

    @Override
    @Transactional
    public CategoryVO update(long id, CategoryUpsertRequest request) {
        ItemCategory category = getById(id);
        if (category == null) {
            throw new BizException("RESOURCE_NOT_FOUND", "分类不存在");
        }
        category.setName(request.getName().trim());
        category.setSortOrder(request.getSortOrder());
        category.setEnabled(request.getEnabled() ? 1 : 0);
        try {
            updateById(category);
        } catch (DuplicateKeyException ex) {
            throw new BizException("CATEGORY_NAME_CONFLICT", "分类名称已存在");
        }
        return toVO(category);
    }
    /** 该方法校验权限和当前状态后执行对应业务操作。 */

    @Override
    @Transactional
    public void delete(long id) {
        if (getById(id) == null) {
            throw new BizException("RESOURCE_NOT_FOUND", "分类不存在");
        }
        Long referenced = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM trade_item WHERE category_id = ?", Long.class, id);
        if (referenced != null && referenced > 0) {
            throw new BizException("CATEGORY_IN_USE", "分类已被商品引用，不能删除");
        }
        removeById(id);
    }

    private CategoryVO toVO(ItemCategory category) {
        return CategoryVO.builder().id(category.getId()).name(category.getName())
                .sortOrder(category.getSortOrder()).enabled(category.getEnabled() != null && category.getEnabled() == 1)
                .build();
    }
}
