package cn.lwccxy.campusloop.system.item.service;

import org.springframework.context.ApplicationEventPublisher;
import cn.lwccxy.campusloop.business.notice.NoticeEvents;
import cn.dev33.satoken.stp.StpUtil;
import cn.lwccxy.campusloop.business.category.domain.entity.ItemCategory;
import cn.lwccxy.campusloop.business.category.mapper.ItemCategoryMapper;
import cn.lwccxy.campusloop.business.item.domain.entity.*;
import cn.lwccxy.campusloop.business.item.mapper.*;
import cn.lwccxy.campusloop.common.enums.ItemStatus;
import cn.lwccxy.campusloop.common.response.PageResponse;
import cn.lwccxy.campusloop.common.security.CurrentUserContext;
import cn.lwccxy.campusloop.system.admin.service.AuditLogService;
import cn.lwccxy.campusloop.system.common.*;
import cn.lwccxy.campusloop.system.item.domain.dto.AdminItemQuery;
import cn.lwccxy.campusloop.system.item.domain.vo.AdminItemVO;
import cn.lwccxy.campusloop.system.item.mapper.AdminItemGuardMapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminItemService {
    private final ApplicationEventPublisher events;
    private final TradeItemMapper items;
    private final ItemImageMapper images;
    private final ItemCategoryMapper categories;
    private final AdminItemGuardMapper orderGuard;
    private final CurrentUserContext current;
    private final AuditLogService audit;

    public PageResponse<AdminItemVO> page(AdminItemQuery q) {
        var page = q.<TradeItem>page();
        String status = AdminSupport.enumFilter(ItemStatus.class, q.getStatus());
        var query =
                new LambdaQueryWrapper<TradeItem>()
                        .eq(status != null, TradeItem::getStatus, status)
                        .eq(q.getSellerId() != null, TradeItem::getSellerId, q.getSellerId())
                        .eq(q.getCategoryId() != null, TradeItem::getCategoryId, q.getCategoryId());
        if (!q.keyword().isEmpty())
            query.and(
                    w ->
                            w.like(TradeItem::getTitle, q.keyword())
                                    .or()
                                    .like(TradeItem::getDescription, q.keyword()));
        if (q.getStartDate() != null)
            query.ge(TradeItem::getCreatedAt, q.getStartDate().atStartOfDay());
        if (q.getEndDate() != null)
            query.lt(TradeItem::getCreatedAt, q.getEndDate().plusDays(1).atStartOfDay());
        items.selectPage(page, query.orderByDesc(TradeItem::getCreatedAt, TradeItem::getId));
        List<Long> ids = page.getRecords().stream().map(TradeItem::getId).toList();
        List<Long> categoryIds =
                page.getRecords().stream()
                        .map(TradeItem::getCategoryId)
                        .filter(java.util.Objects::nonNull)
                        .distinct()
                        .toList();
        Map<Long, String> categoryNames =
                categoryIds.isEmpty()
                        ? Map.of()
                        : categories
                                .selectList(
                                        new LambdaQueryWrapper<ItemCategory>()
                                                .in(ItemCategory::getId, categoryIds))
                                .stream()
                                .collect(
                                        Collectors.toMap(
                                                ItemCategory::getId, ItemCategory::getName));
        Map<Long, List<ItemImage>> byItem =
                ids.isEmpty()
                        ? Map.of()
                        : images
                                .selectList(
                                        new LambdaQueryWrapper<ItemImage>()
                                                .in(ItemImage::getItemId, ids)
                                                .eq(ItemImage::getUploadVerified, 1)
                                                .orderByAsc(
                                                        ItemImage::getSortOrder, ItemImage::getId))
                                .stream()
                                .collect(Collectors.groupingBy(ItemImage::getItemId));
        return PageResponse.success(
                page.getRecords().stream()
                        .map(
                                i ->
                                        AdminItemVO.from(
                                                i,
                                                categoryNames.get(i.getCategoryId()),
                                                byItem.getOrDefault(i.getId(), List.of()).stream()
                                                        .map(ItemImage::getUrl)
                                                        .toList()))
                        .toList(),
                page.getCurrent(),
                page.getTotal(),
                page.getSize());
    }

    public AdminItemVO detail(long id) {
        return toVO(require(id));
    }

    @Transactional
    public void forceOffShelf(long id, String reason) {
        StpUtil.checkRoleOr("ADMIN", "SUPER_ADMIN");
        String explanation = AdminSupport.reason(reason);
        TradeItem item = items.selectForUpdate(id);
        if (item == null) throw AdminSupport.missing("商品");
        if (!ItemStatus.ON_SALE.name().equals(item.getStatus()))
            throw AdminSupport.conflict("仅在售商品可以强制下架");
        if (orderGuard.findActiveOrderForUpdate(id) != null)
            throw AdminSupport.conflict("商品存在进行中的订单，不能强制下架");
        item.setStatus(ItemStatus.OFF_SHELF.name());
        item.setUpdatedAt(AdminSupport.now());
        if (items.updateById(item) != 1) throw AdminSupport.conflict("商品状态已变化，请刷新后重试");
        audit.record(
                current.requireUserId(), "ITEM", id, "FORCE_OFF_SHELF", "SUCCESS", explanation);
        events.publishEvent(new NoticeEvents.Removed(item, explanation));
    }

    private TradeItem require(long id) {
        var i = items.selectById(id);
        if (i == null) throw AdminSupport.missing("商品");
        return i;
    }

    private AdminItemVO toVO(TradeItem item) {
        List<String> urls =
                images
                        .selectList(
                                new LambdaQueryWrapper<ItemImage>()
                                        .eq(ItemImage::getItemId, item.getId())
                                        .eq(ItemImage::getUploadVerified, 1)
                                        .orderByAsc(ItemImage::getSortOrder))
                        .stream()
                        .map(ItemImage::getUrl)
                        .toList();
        ItemCategory category =
                item.getCategoryId() == null ? null : categories.selectById(item.getCategoryId());
        return AdminItemVO.from(item, category == null ? null : category.getName(), urls);
    }
}
