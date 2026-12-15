package cn.lwccxy.campusloop.system.order.service;

import cn.lwccxy.campusloop.business.identity.mapper.SysUserMapper;
import cn.lwccxy.campusloop.business.trade.domain.entity.*;
import cn.lwccxy.campusloop.business.trade.domain.vo.*;
import cn.lwccxy.campusloop.business.trade.mapper.*;
import cn.lwccxy.campusloop.common.enums.*;
import cn.lwccxy.campusloop.common.response.PageResponse;
import cn.lwccxy.campusloop.system.common.AdminSupport;
import cn.lwccxy.campusloop.system.order.domain.dto.AdminOrderQuery;
import cn.lwccxy.campusloop.system.order.domain.vo.AdminOrderDetailVO;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AdminOrderService {
    private final TradeOrderMapper orders;
    private final ItemSnapshotMapper snapshots;
    private final SysUserMapper users;

    public PageResponse<OrderVO> page(AdminOrderQuery q) {
        var page = q.<TradeOrder>page();
        String orderStatus = AdminSupport.enumFilter(OrderStatus.class, q.getOrderStatus());
        String paymentStatus = AdminSupport.enumFilter(PaymentStatus.class, q.getPaymentStatus());
        String refundStatus = AdminSupport.enumFilter(RefundStatus.class, q.getRefundStatus());
        var query =
                new LambdaQueryWrapper<TradeOrder>()
                        .eq(q.getBuyerId() != null, TradeOrder::getBuyerId, q.getBuyerId())
                        .eq(q.getSellerId() != null, TradeOrder::getSellerId, q.getSellerId())
                        .eq(q.getItemId() != null, TradeOrder::getItemId, q.getItemId())
                        .eq(orderStatus != null, TradeOrder::getOrderStatus, orderStatus)
                        .eq(paymentStatus != null, TradeOrder::getPaymentStatus, paymentStatus)
                        .eq(refundStatus != null, TradeOrder::getRefundStatus, refundStatus);
        if (!q.keyword().isEmpty())
            query.and(
                    w ->
                            w.like(TradeOrder::getOrderNo, q.keyword())
                                    .or()
                                    .like(TradeOrder::getItemTitle, q.keyword()));
        if (q.getStartDate() != null)
            query.ge(TradeOrder::getCreatedAt, q.getStartDate().atStartOfDay());
        if (q.getEndDate() != null)
            query.lt(TradeOrder::getCreatedAt, q.getEndDate().plusDays(1).atStartOfDay());
        orders.selectPage(page, query.orderByDesc(TradeOrder::getCreatedAt, TradeOrder::getId));
        return PageResponse.success(
                page.getRecords().stream().map(o -> view(o, null)).toList(),
                page.getCurrent(),
                page.getTotal(),
                page.getSize());
    }

    public AdminOrderDetailVO detail(long id) {
        var order = orders.selectById(id);
        if (order == null) throw AdminSupport.missing("订单");
        var snapshot =
                snapshots.selectOne(
                        new LambdaQueryWrapper<ItemSnapshot>().eq(ItemSnapshot::getOrderId, id));
        var buyer = users.selectById(order.getBuyerId());
        var seller = users.selectById(order.getSellerId());
        return new AdminOrderDetailVO(
                view(order, snapshot),
                buyer == null ? null : buyer.getNickname(),
                seller == null ? null : seller.getNickname());
    }

    private OrderVO view(TradeOrder order, ItemSnapshot s) {
        ItemSnapshotVO snapshot =
                s == null
                        ? null
                        : ItemSnapshotVO.builder()
                                .id(s.getId())
                                .title(s.getTitle())
                                .description(s.getDescription())
                                .price(s.getPrice())
                                .categoryName(s.getCategoryName())
                                .conditionLevel(s.getConditionLevel())
                                .imageUrls(s.getImageUrls())
                                .createdAt(s.getCreatedAt())
                                .build();
        return OrderVO.builder()
                .id(order.getId())
                .orderNo(order.getOrderNo())
                .itemId(order.getItemId())
                .itemTitle(order.getItemTitle())
                .itemDescription(order.getItemDescription())
                .itemImageUrls(order.getItemImageUrls())
                .itemPrice(order.getItemPrice())
                .buyerId(order.getBuyerId())
                .sellerId(order.getSellerId())
                .orderAmount(order.getOrderAmount())
                .meetupLocation(order.getMeetupLocation())
                .orderStatus(order.getOrderStatus())
                .paymentStatus(order.getPaymentStatus())
                .alipayTradeNo(order.getAlipayTradeNo())
                .paymentDeadlineAt(order.getPaymentDeadlineAt())
                .paidAt(order.getPaidAt())
                .refundStatus(order.getRefundStatus())
                .refundNo(order.getRefundNo())
                .refundReason(order.getRefundReason())
                .refundedAt(order.getRefundedAt())
                .completedAt(order.getCompletedAt())
                .closedAt(order.getClosedAt())
                .closeReason(order.getCloseReason())
                .createdAt(order.getCreatedAt())
                .updatedAt(order.getUpdatedAt())
                .snapshot(snapshot)
                .build();
    }
}
