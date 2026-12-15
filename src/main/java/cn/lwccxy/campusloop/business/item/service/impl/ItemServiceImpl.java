package cn.lwccxy.campusloop.business.item.service.impl;

import org.springframework.context.ApplicationEventPublisher;
import cn.lwccxy.campusloop.business.notice.NoticeEvents;
import cn.lwccxy.campusloop.business.category.domain.entity.ItemCategory;
import cn.lwccxy.campusloop.business.category.mapper.ItemCategoryMapper;
import cn.lwccxy.campusloop.business.favorite.domain.entity.UserFavorite;
import cn.lwccxy.campusloop.business.favorite.mapper.UserBrowseHistoryMapper;
import cn.lwccxy.campusloop.business.favorite.mapper.UserFavoriteMapper;
import cn.lwccxy.campusloop.business.identity.domain.entity.SysUser;
import cn.lwccxy.campusloop.business.identity.mapper.SysUserMapper;
import cn.lwccxy.campusloop.business.item.domain.dto.ItemCreateRequest;
import cn.lwccxy.campusloop.business.item.domain.dto.ItemQueryRequest;
import cn.lwccxy.campusloop.business.item.domain.dto.ItemUpdateRequest;
import cn.lwccxy.campusloop.business.item.domain.dto.MyItemQueryRequest;
import cn.lwccxy.campusloop.business.item.domain.entity.ItemImage;
import cn.lwccxy.campusloop.business.item.domain.entity.ContentModerationRecord;
import cn.lwccxy.campusloop.business.item.domain.entity.TradeItem;
import cn.lwccxy.campusloop.business.item.domain.vo.ItemDetailVO;
import cn.lwccxy.campusloop.business.item.domain.vo.ItemListVO;
import cn.lwccxy.campusloop.business.item.domain.vo.ItemReviewVO;
import cn.lwccxy.campusloop.business.item.mapper.ItemImageMapper;
import cn.lwccxy.campusloop.business.item.mapper.TradeItemMapper;
import cn.lwccxy.campusloop.business.item.mapper.TradeItemMapper.ItemCounts;
import cn.lwccxy.campusloop.business.item.mapper.ContentModerationRecordMapper;
import cn.lwccxy.campusloop.business.item.service.ItemService;
import cn.lwccxy.campusloop.business.item.service.ItemImageStorageService;
import cn.lwccxy.campusloop.common.enums.ItemStatus;
import cn.lwccxy.campusloop.business.trade.mapper.TradeOrderMapper;
import cn.lwccxy.campusloop.common.exception.BizException;
import cn.lwccxy.campusloop.common.response.PageResponse;
import cn.lwccxy.campusloop.common.security.CurrentUserContext;
import cn.lwccxy.campusloop.common.security.ResourceAuthorizationService;
import cn.lwccxy.campusloop.common.security.TradeEligibilityService;
import cn.lwccxy.campusloop.system.admin.service.AuditLogService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
/** ItemServiceImpl：业务服务实现。 */
@Service
public class ItemServiceImpl extends ServiceImpl<TradeItemMapper, TradeItem> implements ItemService {
    private final ApplicationEventPublisher events;
    private final ItemImageMapper imageMapper;
    private final ItemCategoryMapper categoryMapper;
    private final CurrentUserContext currentUser;
    private final ResourceAuthorizationService authorization;
    private final TradeEligibilityService tradeEligibility;
    private final TradeOrderMapper orderMapper;
    private final ItemImageStorageService imageStorage;
    private final ContentModerationRecordMapper moderationMapper;
    private final AuditLogService auditLogService;
    private final UserBrowseHistoryMapper browseHistoryMapper;
    private final UserFavoriteMapper favoriteMapper;
    private final SysUserMapper userMapper;

    public ItemServiceImpl(ItemImageMapper imageMapper, ItemCategoryMapper categoryMapper,
                           CurrentUserContext currentUser, ResourceAuthorizationService authorization,
                           TradeEligibilityService tradeEligibility, ItemImageStorageService imageStorage,
                           ContentModerationRecordMapper moderationMapper, AuditLogService auditLogService,
                           TradeOrderMapper orderMapper, UserBrowseHistoryMapper browseHistoryMapper,
                           UserFavoriteMapper favoriteMapper, SysUserMapper userMapper, ApplicationEventPublisher events) {
        this.events = events;
        this.imageMapper = imageMapper;
        this.categoryMapper = categoryMapper;
        this.currentUser = currentUser;
        this.authorization = authorization;
        this.tradeEligibility = tradeEligibility;
        this.orderMapper = orderMapper;
        this.imageStorage = imageStorage;
        this.moderationMapper = moderationMapper;
        this.auditLogService = auditLogService;
        this.browseHistoryMapper = browseHistoryMapper;
        this.favoriteMapper = favoriteMapper;
        this.userMapper = userMapper;
    }

    /** 默认分页查询在售商品，也支持按卖家查询其在售或已售商品。 */

    @Override
    public PageResponse<ItemListVO> publicPage(ItemQueryRequest request) {
        long pageNo = Math.max(1, request.getPageNo());
        long pageSize = Math.min(PageResponse.MAX_PAGE_SIZE, Math.max(1, request.getPageSize()));
        LambdaQueryWrapper<TradeItem> query = publicQuery(request);
        if ("priceAsc".equals(request.getSortBy())) {
            query.orderByAsc(TradeItem::getPrice);
        } else if ("priceDesc".equals(request.getSortBy())) {
            query.orderByDesc(TradeItem::getPrice);
        } else {
            query.orderByDesc(TradeItem::getCreatedAt);
        }
        Page<TradeItem> page = page(new Page<>(pageNo, pageSize), query);
        List<TradeItem> items = page.getRecords();
        List<Long> itemIds = items.stream().map(TradeItem::getId).toList();
        Map<Long, ItemCounts> counts = itemIds.isEmpty() ? Map.of() : getBaseMapper().selectCountsByItemIds(itemIds);
        Map<Long, String> mainImages = new HashMap<>();
        Map<Long, SysUser> sellers = new HashMap<>();
        if (!items.isEmpty()) {
            List<Long> sellerIds = items.stream().map(TradeItem::getSellerId).distinct().toList();
            userMapper.selectList(new LambdaQueryWrapper<SysUser>()
                            .select(SysUser::getId, SysUser::getNickname, SysUser::getAvatarUrl)
                            .in(SysUser::getId, sellerIds))
                    .forEach(seller -> sellers.put(seller.getId(), seller));
            imageMapper.selectList(new LambdaQueryWrapper<ItemImage>()
                            .in(ItemImage::getItemId, itemIds)
                            .eq(ItemImage::getUploadVerified, 1)
                            .orderByAsc(ItemImage::getSortOrder))
                    .forEach(image -> mainImages.putIfAbsent(image.getItemId(), image.getUrl()));
        }
        return PageResponse.success(items.stream().map(item -> toListVO(item, mainImages.get(item.getId()),
                        sellers.get(item.getSellerId()), counts.get(item.getId()))).toList(),
                page.getCurrent(), page.getTotal(), pageSize);
    }
    /** 读取公开商品详情并执行可见性校验。 */

    @Override
    public ItemDetailVO publicDetail(long id) {
        TradeItem item = getById(id);
        if (item == null || !isPublic(item)) {
            throw new BizException("RESOURCE_NOT_FOUND", "商品不存在");
        }
        return toDetailVO(item);
    }

    @Override
    public List<ItemDetailVO> myItems(MyItemQueryRequest request) {
        long sellerId = currentUser.requireUserId();
        LambdaQueryWrapper<TradeItem> query = new LambdaQueryWrapper<TradeItem>()
                .eq(TradeItem::getSellerId, sellerId);
        if (request.getStatus() != null) {
            query.eq(TradeItem::getStatus, request.getStatus().name());
        }
        if (request.getKeyword() != null && !request.getKeyword().isBlank()) {
            String keyword = request.getKeyword().trim();
            query.and(q -> q.like(TradeItem::getTitle, keyword)
                    .or().like(TradeItem::getMeetupLocation, keyword));
        }
        return list(query.orderByDesc(TradeItem::getCreatedAt, TradeItem::getId))
                .stream().map(this::toDetailVO).toList();
    }

    @Override
    public ItemDetailVO myItemDetail(long id) {
        long sellerId = currentUser.requireUserId();
        TradeItem item = getById(id);
        if (item == null || item.getSellerId() != sellerId) {
            throw new BizException("RESOURCE_NOT_FOUND", "商品不存在");
        }
        return toDetailVO(item);
    }
    /** 该方法校验请求和业务前置条件后创建相应数据。 */

    @Override
    @Transactional
    public ItemDetailVO create(ItemCreateRequest request) {
        long sellerId = currentUser.requireUserId();
        tradeEligibility.assertEligible(sellerId);
        validateCategory(request.getCategoryId());
        TradeItem item = new TradeItem();
        copy(request, item);
        item.setSellerId(sellerId);
        item.setStatus(ItemStatus.PENDING_REVIEW.name());
        save(item);
        replaceImages(item.getId(), request.getImageUrls());
        recordPendingReview(item);
        return toDetailVO(item);
    }
    /** 该方法校验权限和当前状态后执行对应业务操作。 */

    @Override
    @Transactional
    public ItemDetailVO update(long id, ItemUpdateRequest request) {
        TradeItem item = requireOwnerItem(id);
        requireEditable(item);
        requireNoActiveOrder(id);
        tradeEligibility.assertEligible(item.getSellerId());
        validateCategory(request.getCategoryId());
        copy(request, item);
        item.setStatus(ItemStatus.PENDING_REVIEW.name());
        if (!updateById(item)) throw new BizException("RESOURCE_CONFLICT", "商品状态已变化");
        replaceImages(item.getId(), request.getImageUrls());
        recordPendingReview(item);
        return toDetailVO(item);
    }
    /** 校验商品所有权后将本人商品下架。 */

    @Override
    @Transactional
    public void takeOff(long id) {
        TradeItem item = requireOwnerItem(id);
        if (ItemStatus.OFF_SHELF.name().equals(item.getStatus())) return;
        requireTransition(item, ItemStatus.OFF_SHELF);
        requireNoActiveOrder(id);
        item.setStatus(ItemStatus.OFF_SHELF.name());
        if (!updateById(item)) throw new BizException("RESOURCE_CONFLICT", "商品状态已变化");
    }
    /** 更新下架商品内容并重新提交商品审核。 */

    @Override
    @Transactional
    public ItemDetailVO relist(long id, ItemUpdateRequest request) {
        TradeItem item = requireOwnerItem(id);
        if (!ItemStatus.OFF_SHELF.name().equals(item.getStatus()) && !ItemStatus.REJECTED.name().equals(item.getStatus())) {
            throw new BizException("ITEM_STATE_CONFLICT", "仅下架或审核拒绝的商品可以重新提交上架");
        }
        requireTransition(item, ItemStatus.PENDING_REVIEW);
        requireNoActiveOrder(id);
        tradeEligibility.assertEligible(item.getSellerId());
        validateCategory(request.getCategoryId());
        copy(request, item);
        item.setStatus(ItemStatus.PENDING_REVIEW.name());
        if (!updateById(item)) throw new BizException("RESOURCE_CONFLICT", "商品状态已变化");
        replaceImages(item.getId(), request.getImageUrls());
        recordPendingReview(item);
        return toDetailVO(item);
    }

    private LambdaQueryWrapper<TradeItem> publicQuery(ItemQueryRequest request) {
        String status = request.getStatus();
        if (!ItemStatus.ON_SALE.name().equals(status) && !ItemStatus.SOLD.name().equals(status)) {
            throw new BizException("INVALID_ARGUMENT", "公开商品仅支持查询 ON_SALE 或 SOLD 状态");
        }
        if (request.getSellerId() != null && request.getSellerId() < 1) {
            throw new BizException("INVALID_ARGUMENT", "卖家用户编号必须为正整数");
        }
        if (ItemStatus.SOLD.name().equals(status) && request.getSellerId() == null) {
            throw new BizException("INVALID_ARGUMENT", "查询已售商品时必须指定 sellerId");
        }
        LambdaQueryWrapper<TradeItem> query = new LambdaQueryWrapper<TradeItem>()
                .eq(TradeItem::getStatus, status);
        if (request.getSellerId() != null) query.eq(TradeItem::getSellerId, request.getSellerId());
        if (request.getCategoryId() != null) query.eq(TradeItem::getCategoryId, request.getCategoryId());
        if (request.getMeetupLocation() != null && !request.getMeetupLocation().isBlank()) {
            query.like(TradeItem::getMeetupLocation, request.getMeetupLocation().trim());
        }
        if (request.getMinPrice() != null) query.ge(TradeItem::getPrice, request.getMinPrice());
        if (request.getMaxPrice() != null) query.le(TradeItem::getPrice, request.getMaxPrice());
        if (request.getConditionLevel() != null && !request.getConditionLevel().isBlank()) {
            query.eq(TradeItem::getConditionLevel, request.getConditionLevel());
        }
        if (request.getKeyword() != null && !request.getKeyword().isBlank()) {
            query.and(wrapper -> wrapper.like(TradeItem::getTitle, request.getKeyword().trim())
                    .or().like(TradeItem::getDescription, request.getKeyword().trim()));
        }
        return query;
    }

    private TradeItem requireOwnerItem(long id) {
        TradeItem item = getBaseMapper().selectForUpdate(id);
        if (item == null) throw new BizException("RESOURCE_NOT_FOUND", "商品不存在");
        authorization.requireOwner(item.getSellerId());
        return item;
    }

    private void requireEditable(TradeItem item) {
        if (ItemStatus.PENDING_REVIEW.name().equals(item.getStatus())) {
            throw new BizException("ITEM_AUDIT_IN_PROGRESS", "商品审核中不能修改");
        }
        requireTransition(item, ItemStatus.PENDING_REVIEW);
    }

    private void requireTransition(TradeItem item, ItemStatus target) {
        if (!ItemStatus.valueOf(item.getStatus()).canTransitionTo(target)) {
            throw new BizException("ITEM_STATE_CONFLICT", "当前商品状态不允许此操作");
        }
    }

    private void requireNoActiveOrder(long itemId) {
        if (orderMapper.countActiveOrdersForItem(itemId) > 0) {
            throw new BizException("ITEM_STATE_CONFLICT", "商品有进行中的订单，不能修改或下架");
        }
    }

    private void validateCategory(long categoryId) {
        ItemCategory category = categoryMapper.selectById(categoryId);
        if (category == null || category.getEnabled() == null || category.getEnabled() != 1) {
            throw new BizException("CATEGORY_NOT_FOUND", "分类不存在或已停用");
        }
    }

    private void copy(ItemCreateRequest request, TradeItem item) {
        item.setCategoryId(request.getCategoryId());
        item.setTitle(request.getTitle().trim());
        item.setDescription(request.getDescription().trim());
        item.setPrice(request.getPrice());
        item.setConditionLevel(request.getConditionLevel().trim());
        item.setTradeMethod("MEETUP");
        item.setMeetupLocation(request.getMeetupLocation());
    }

    private void replaceImages(long itemId, List<String> urls) {
        // 先校验全部图片，再解绑旧关联；直接删除会导致保留的旧图无法通过所有权校验。
        List<ItemImage> selected = new java.util.ArrayList<>();
        for (String url : urls == null ? List.<String>of() : urls) {
            ItemImage uploaded = imageMapper.selectOne(new LambdaQueryWrapper<ItemImage>()
                    .eq(ItemImage::getUrl, url)
                    .eq(ItemImage::getOwnerId, currentUser.requireUserId())
                    .eq(ItemImage::getUploadVerified, 1));
            if (uploaded == null || (uploaded.getItemId() != null && uploaded.getItemId() != itemId)
                    || !imageStorage.exists(url)) {
                throw new BizException("IMAGE_NOT_FOUND", "图片对象不存在、未上传或不属于当前用户");
            }
            selected.add(uploaded);
        }
        imageMapper.update(new ItemImage(), new LambdaUpdateWrapper<ItemImage>()
                .eq(ItemImage::getItemId, itemId).set(ItemImage::getItemId, null));
        for (int index = 0; index < selected.size(); index++) {
            ItemImage uploaded = selected.get(index);
            uploaded.setItemId(itemId);
            uploaded.setSortOrder(index);
            imageMapper.updateById(uploaded);
        }
    }

    private boolean isPublic(TradeItem item) {
        return ItemStatus.ON_SALE.name().equals(item.getStatus());
    }

    private ItemListVO toListVO(TradeItem item, String mainImageUrl, SysUser seller, ItemCounts counts) {
        return ItemListVO.builder().id(item.getId()).sellerId(item.getSellerId()).categoryId(item.getCategoryId())
                .sellerNickname(seller == null ? null : seller.getNickname())
                .sellerAvatarUrl(seller == null ? null : seller.getAvatarUrl())
                .title(item.getTitle()).description(item.getDescription())
                .viewCount(counts == null ? 0L : counts.viewCount())
                .favoriteCount(counts == null ? 0L : counts.favoriteCount())
                .price(item.getPrice()).conditionLevel(item.getConditionLevel())
                .meetupLocation(item.getMeetupLocation()).status(item.getStatus()).mainImageUrl(mainImageUrl).build();
    }

    private ItemDetailVO toDetailVO(TradeItem item) {
        String rejectionReason = null;
        if (ItemStatus.REJECTED.name().equals(item.getStatus())) {
            ContentModerationRecord latest = moderationMapper.selectOne(new LambdaQueryWrapper<ContentModerationRecord>()
                    .eq(ContentModerationRecord::getTargetType, "ITEM")
                    .eq(ContentModerationRecord::getTargetId, item.getId())
                    .orderByDesc(ContentModerationRecord::getContentVersion).last("LIMIT 1"));
            if (latest != null && "REJECTED".equals(latest.getDecision())) rejectionReason = latest.getReason();
        }
        SysUser seller = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .select(SysUser::getNickname, SysUser::getAvatarUrl)
                .eq(SysUser::getId, item.getSellerId()));
        List<String> images = imageMapper.selectList(new LambdaQueryWrapper<ItemImage>()
                .eq(ItemImage::getItemId, item.getId()).eq(ItemImage::getUploadVerified, 1)
                .orderByAsc(ItemImage::getSortOrder))
                .stream().map(ItemImage::getUrl).toList();
        return ItemDetailVO.builder().id(item.getId()).sellerId(item.getSellerId()).categoryId(item.getCategoryId())
                .sellerNickname(seller == null ? null : seller.getNickname())
                .sellerAvatarUrl(seller == null ? null : seller.getAvatarUrl())
                .title(item.getTitle()).description(item.getDescription()).price(item.getPrice())
                .conditionLevel(item.getConditionLevel()).tradeMethod(item.getTradeMethod())
                .meetupLocation(item.getMeetupLocation())
                .createdAt(item.getCreatedAt())
                .viewCount(browseHistoryMapper.sumViewCountByItemId(item.getId()))
                .favoriteCount(favoriteMapper.selectCount(new LambdaQueryWrapper<UserFavorite>()
                        .eq(UserFavorite::getItemId, item.getId())))
                .status(item.getStatus()).rejectionReason(rejectionReason).imageUrls(images).build();
    }

    private void recordPendingReview(TradeItem item) {
        // 保留审核记录表原有的轮次编号，独立于商品实体；商品行锁串行化重新提交。
        ContentModerationRecord previous = moderationMapper.selectOne(new LambdaQueryWrapper<ContentModerationRecord>()
                .eq(ContentModerationRecord::getTargetType, "ITEM")
                .eq(ContentModerationRecord::getTargetId, item.getId())
                .orderByDesc(ContentModerationRecord::getContentVersion).last("LIMIT 1"));
        ContentModerationRecord record = new ContentModerationRecord();
        record.setTargetType("ITEM");
        record.setTargetId(item.getId());
        record.setStage("MANUAL");
        record.setDecision("PENDING");
        record.setContentVersion(previous == null ? 1 : previous.getContentVersion() + 1);
        moderationMapper.insert(record);
    }
    /** 按创建时间查询待管理员审核的申请。 */

    @Override
    public List<ItemReviewVO> pendingReviews() {
        return lambdaQuery().eq(TradeItem::getStatus, ItemStatus.PENDING_REVIEW.name())
                .orderByAsc(TradeItem::getCreatedAt).list().stream().map(this::toReviewVO).toList();
    }
    /** 按审核结论更新申请状态并写入管理员审计记录。 */

    @Override
    @Transactional
    public ItemReviewVO review(long id, boolean approve, String reason, long operatorId) {
        if (reason == null || reason.isBlank() || reason.length() > 1000) {
            throw new BizException("INVALID_ARGUMENT", "审核原因不能为空且不能超过 1000 字");
        }
        TradeItem item = getBaseMapper().selectForUpdate(id);
        if (item == null) throw new BizException("RESOURCE_NOT_FOUND", "商品不存在");
        if (!ItemStatus.PENDING_REVIEW.name().equals(item.getStatus())) {
            throw new BizException("RESOURCE_CONFLICT", "商品不在待审核状态");
        }
        ContentModerationRecord pending = moderationMapper.selectOne(new LambdaQueryWrapper<ContentModerationRecord>()
                .eq(ContentModerationRecord::getTargetType, "ITEM")
                .eq(ContentModerationRecord::getTargetId, id)
                .eq(ContentModerationRecord::getDecision, "PENDING")
                .orderByDesc(ContentModerationRecord::getId).last("LIMIT 1"));
        if (pending == null) throw new BizException("RESOURCE_CONFLICT", "待审核记录不存在");
        String result = approve ? "APPROVED" : "REJECTED";
        ItemStatus targetStatus = approve ? ItemStatus.ON_SALE : ItemStatus.REJECTED;
        requireTransition(item, targetStatus);
        boolean updated = update(new TradeItem(), new LambdaUpdateWrapper<TradeItem>()
                .eq(TradeItem::getId, id)
                .eq(TradeItem::getStatus, ItemStatus.PENDING_REVIEW.name())
                .eq(TradeItem::getVersion, item.getVersion())
                .set(TradeItem::getStatus, targetStatus.name())
                .set(TradeItem::getVersion, item.getVersion() + 1));
        if (!updated) throw new BizException("RESOURCE_CONFLICT", "商品审核已被其他管理员处理");
        int reviewUpdated = moderationMapper.update(new ContentModerationRecord(),
                new LambdaUpdateWrapper<ContentModerationRecord>()
                        .eq(ContentModerationRecord::getId, pending.getId())
                        .eq(ContentModerationRecord::getDecision, "PENDING")
                        .set(ContentModerationRecord::getDecision, result)
                        .set(ContentModerationRecord::getReason, reason.trim())
                        .set(ContentModerationRecord::getOperatorId, operatorId));
        if (reviewUpdated == 0) throw new BizException("RESOURCE_CONFLICT", "商品审核记录已被处理");
        auditLogService.record(operatorId, "ITEM", id, approve ? "APPROVE" : "REJECT", result, reason.trim());
        item.setStatus(targetStatus.name());
        events.publishEvent(new NoticeEvents.Review(item, pending.getId(), approve, reason.trim()));
        return toReviewVO(item);
    }

    private ItemReviewVO toReviewVO(TradeItem item) {
        return ItemReviewVO.builder().id(item.getId()).sellerId(item.getSellerId())
                .categoryId(item.getCategoryId()).title(item.getTitle()).description(item.getDescription())
                .price(item.getPrice()).conditionLevel(item.getConditionLevel())
                .status(item.getStatus())
                .imageUrls(imageMapper.selectList(new LambdaQueryWrapper<ItemImage>()
                        .eq(ItemImage::getItemId, item.getId()).eq(ItemImage::getUploadVerified, 1)
                        .orderByAsc(ItemImage::getSortOrder)).stream().map(ItemImage::getUrl).toList())
                .build();
    }
}
