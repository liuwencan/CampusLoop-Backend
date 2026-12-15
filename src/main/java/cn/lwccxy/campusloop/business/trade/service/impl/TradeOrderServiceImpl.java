package cn.lwccxy.campusloop.business.trade.service.impl;

import org.springframework.context.ApplicationEventPublisher;
import cn.lwccxy.campusloop.business.notice.NoticeEvents;
import static cn.lwccxy.campusloop.business.notice.NoticeType.*;
import cn.lwccxy.campusloop.business.category.mapper.ItemCategoryMapper;
import cn.lwccxy.campusloop.business.item.domain.entity.ItemImage;
import cn.lwccxy.campusloop.business.item.mapper.*;
import cn.lwccxy.campusloop.business.pay.service.AlipayGateway;
import cn.lwccxy.campusloop.business.pay.service.AlipayGateway.*;
import cn.lwccxy.campusloop.business.trade.domain.dto.*;
import cn.lwccxy.campusloop.business.trade.domain.entity.*;
import cn.lwccxy.campusloop.business.trade.domain.vo.*;
import cn.lwccxy.campusloop.business.trade.mapper.*;
import cn.lwccxy.campusloop.business.trade.service.TradeOrderService;
import cn.lwccxy.campusloop.common.enums.*;
import cn.lwccxy.campusloop.common.exception.BizException;
import cn.lwccxy.campusloop.common.security.*;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.math.BigDecimal;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** 外部支付调用与短数据库事务分开。 */
@Service
@Slf4j
public class TradeOrderServiceImpl extends ServiceImpl<TradeOrderMapper, TradeOrder> implements TradeOrderService {
    private final ApplicationEventPublisher events;
    private final TradeItemMapper items;
    private final ItemImageMapper images;
    private final ItemCategoryMapper categories;
    private final ItemSnapshotMapper snapshots;
    private final CurrentUserContext user;
    private final ResourceAuthorizationService authorization;
    private final TradeEligibilityService eligibility;
    private final AlipayGateway alipay;
    private final TransactionTemplate tx;

    public TradeOrderServiceImpl(TradeItemMapper items, ItemImageMapper images, ItemCategoryMapper categories,
            ItemSnapshotMapper snapshots, CurrentUserContext user, ResourceAuthorizationService authorization,
            TradeEligibilityService eligibility, AlipayGateway alipay, PlatformTransactionManager transactionManager, ApplicationEventPublisher events) {
        this.events = events;
        this.items = items; this.images = images; this.categories = categories; this.snapshots = snapshots;
        this.user = user; this.authorization = authorization; this.eligibility = eligibility; this.alipay = alipay;
        this.tx = new TransactionTemplate(transactionManager);
    }

    @Override
    public OrderVO create(long itemId, OrderCreateRequest request) {
        long buyerId = user.requireUserId();
        eligibility.assertEligible(buyerId);
        if (request.getMeetupLocation() == null || request.getMeetupLocation().isBlank()
                || request.getMeetupLocation().trim().length() > 255) throw conflict("请填写有效面交地点");
        return tx.execute(status -> {
            var item = items.selectForUpdate(itemId);
            if (item == null || !ItemStatus.ON_SALE.name().equals(item.getStatus())) throw conflict("商品当前不可交易");
            if (item.getSellerId().equals(buyerId)) throw new BizException("ORDER_SELF_PURCHASE", "不能购买自己发布的商品");
            if (getBaseMapper().countActiveOrdersForItem(itemId) > 0) throw conflict("商品已有进行中的订单");
            var category = categories.selectById(item.getCategoryId());
            if (category == null) throw conflict("商品分类不存在");
            List<String> urls = images.selectList(new LambdaQueryWrapper<ItemImage>()
                    .eq(ItemImage::getItemId, itemId).eq(ItemImage::getUploadVerified, 1)
                    .orderByAsc(ItemImage::getSortOrder)).stream().map(ItemImage::getUrl).toList();
            TradeOrder order = new TradeOrder();
            order.setOrderNo("CO" + UUID.randomUUID().toString().replace("-", ""));
            order.setItemId(itemId); order.setBuyerId(buyerId); order.setSellerId(item.getSellerId());
            order.setItemTitle(item.getTitle()); order.setItemDescription(item.getDescription());
            order.setItemPrice(item.getPrice()); order.setItemImageUrls(urls); order.setOrderAmount(item.getPrice());
            order.setMeetupLocation(request.getMeetupLocation().trim());
            order.setOrderStatus(OrderStatus.PENDING_PAYMENT.name()); order.setPaymentStatus(PaymentStatus.UNPAID.name());
            order.setRefundStatus(RefundStatus.NONE.name()); order.setPaymentDeadlineAt(now().plusMinutes(30));
            if (!save(order)) throw conflict("创建订单失败");
            ItemSnapshot snapshot = new ItemSnapshot();
            snapshot.setOrderId(order.getId()); snapshot.setTitle(item.getTitle()); snapshot.setDescription(item.getDescription());
            snapshot.setPrice(item.getPrice()); snapshot.setImageUrls(urls); snapshot.setCategoryName(category.getName());
            snapshot.setConditionLevel(item.getConditionLevel()); snapshots.insert(snapshot);
            events.publishEvent(new NoticeEvents.Order(order, ORDER_CREATED));
            return view(getById(order.getId()));
        });
    }

    @Override
    public List<OrderVO> currentOrders() {
        long id = user.requireUserId();
        return lambdaQuery().and(q -> q.eq(TradeOrder::getBuyerId, id).or().eq(TradeOrder::getSellerId, id))
                .orderByDesc(TradeOrder::getCreatedAt).list().stream().map(this::view).toList();
    }

    @Override
    public OrderVO detail(long id) {
        TradeOrder order = require(id); authorization.requireParticipant(order.getBuyerId(), order.getSellerId());
        return view(order);
    }

    @Override
    public TradeOrder requirePayable(long id) {
        return tx.execute(status -> {
            TradeOrder order = lock(id); authorization.requireOwner(order.getBuyerId());
            if (!OrderStatus.PENDING_PAYMENT.name().equals(order.getOrderStatus())
                    || !PaymentStatus.UNPAID.name().equals(order.getPaymentStatus())
                    || order.getCloseReason() != null) throw conflict("订单当前不能支付");
            if (!order.getPaymentDeadlineAt().isAfter(now())) throw new BizException("ORDER_PAYMENT_EXPIRED", "订单支付已超时");
            return order;
        });
    }

    @Override
    public OrderVO refresh(long id) {
        TradeOrder order = require(id); authorization.requireParticipant(order.getBuyerId(), order.getSellerId());
        if (PaymentStatus.UNPAID.name().equals(order.getPaymentStatus())
                && !OrderStatus.CLOSED.name().equals(order.getOrderStatus())) {
            PaymentResult result = alipay.query(order.getOrderNo());
            if (result.state() == PaymentState.PAID) confirmPayment(id, result);
            else if (result.state() == PaymentState.CLOSED) closeLocal(id, "支付宝交易已关闭");
        }
        order = require(id);
        if (RefundStatus.PROCESSING.name().equals(order.getRefundStatus())) settleRefund(order, alipay.queryRefund(order));
        return view(require(id));
    }

    @Override
    public OrderVO complete(long id) {
        // 与下单/卖家编辑保持商品先锁，订单后锁，避免更改已占用商品。
        TradeOrder initial = require(id); authorization.requireOwner(initial.getBuyerId());
        return tx.execute(status -> {
            var item = items.selectForUpdate(initial.getItemId());
            TradeOrder order = lock(id); authorization.requireOwner(order.getBuyerId());
            if (OrderStatus.COMPLETED.name().equals(order.getOrderStatus())) return view(order);
            if (!OrderStatus.WAITING_HANDOVER.name().equals(order.getOrderStatus())
                    || !PaymentStatus.PAID.name().equals(order.getPaymentStatus())
                    || !RefundStatus.NONE.name().equals(order.getRefundStatus())) throw conflict("退款未解决或订单当前不能完成");
            if (item == null || !ItemStatus.ON_SALE.name().equals(item.getStatus())) throw conflict("商品状态已变化");
            item.setStatus(ItemStatus.SOLD.name());
            if (items.updateById(item) != 1) throw conflict("商品状态已变化");
            order.setOrderStatus(OrderStatus.COMPLETED.name()); order.setCompletedAt(now()); store(order);
            events.publishEvent(new NoticeEvents.Order(order, ORDER_COMPLETED));
            return view(require(id));
        });
    }

    @Override
    public OrderVO cancel(long id) {
        TradeOrder order = require(id); authorization.requireOwner(order.getBuyerId());
        if (OrderStatus.CLOSED.name().equals(order.getOrderStatus())) return view(order);
        if (OrderStatus.COMPLETED.name().equals(order.getOrderStatus())) throw conflict("交易已完成，不能取消或退款");
        if (PaymentStatus.PAID.name().equals(order.getPaymentStatus())) return refundWithReason(id, "买家取消交易");
        closeUnpaid(id, "买家取消", false);
        order = require(id);
        if (PaymentStatus.PAID.name().equals(order.getPaymentStatus())
                && !RefundStatus.SUCCESS.name().equals(order.getRefundStatus())) return refundWithReason(id, "买家取消交易");
        return view(order);
    }

    @Override
    public OrderVO refund(long id, RefundCreateRequest request) { return refundWithReason(id, request.getReason()); }

    private OrderVO refundWithReason(long id, String reason) {
        if (reason == null || reason.isBlank() || reason.trim().length() > 256) throw conflict("退款原因不能为空且不能超过256字");
        boolean[] submit = {false};
        TradeOrder prepared = tx.execute(status -> {
            TradeOrder order = lock(id); authorization.requireOwner(order.getBuyerId());
            if (RefundStatus.SUCCESS.name().equals(order.getRefundStatus())) return order;
            if (!OrderStatus.WAITING_HANDOVER.name().equals(order.getOrderStatus())
                    || !PaymentStatus.PAID.name().equals(order.getPaymentStatus())) throw conflict("仅已支付且未完成的订单可以退款");
            if (order.getAlipayTradeNo() == null) {
                throw conflict("该订单是旧模拟支付数据，无支付宝交易，不能发起沙箱退款");
            }
            if (!RefundStatus.PROCESSING.name().equals(order.getRefundStatus())) {
                if (order.getRefundNo() == null) order.setRefundNo("REFUND_" + order.getOrderNo());
                if (order.getRefundReason() == null) order.setRefundReason(reason.trim());
                order.setRefundStatus(RefundStatus.PROCESSING.name()); store(order); submit[0] = true;
            }
            return order;
        });
        if (RefundStatus.SUCCESS.name().equals(prepared.getRefundStatus())) return view(prepared);
        RefundResult result = submit[0] ? alipay.refund(prepared) : alipay.queryRefund(prepared);
        // 沿用固定退款号重试，在途同号请求由支付宝幂等处理。
        if (result.state() == RefundState.NOT_FOUND) result = alipay.refund(prepared);
        settleRefund(prepared, result);
        return view(require(id));
    }

    private void settleRefund(TradeOrder expected, RefundResult result) {
        if (result.state() != RefundState.SUCCESS && result.state() != RefundState.FAILED) return;
        tx.executeWithoutResult(status -> {
            TradeOrder order = lock(expected.getId());
            if (RefundStatus.SUCCESS.name().equals(order.getRefundStatus())) return;
            if (!Objects.equals(order.getRefundNo(), expected.getRefundNo())
                    || !RefundStatus.PROCESSING.name().equals(order.getRefundStatus())) throw conflict("退款状态已变化");
            if (result.state() == RefundState.SUCCESS) {
                order.setRefundStatus(RefundStatus.SUCCESS.name()); order.setRefundedAt(result.refundedAt() == null ? now() : result.refundedAt());
                order.setOrderStatus(OrderStatus.CLOSED.name()); order.setClosedAt(now()); order.setCloseReason("退款成功");
                events.publishEvent(new NoticeEvents.Order(order, ORDER_REFUND_SUCCESS));
                events.publishEvent(new NoticeEvents.Order(order, ORDER_CANCELLED, "退款成功"));
            } else order.setRefundStatus(RefundStatus.FAILED.name());
            store(order);
        });
    }

    @Override
    public void handlePaymentNotification(Map<String, String> parameters) {
        // 此方法只接收控制器已验签通过的数据，仍检查订单归属字段及金额。
        String orderNo = parameters.get("out_trade_no");
        TradeOrder order = getOne(new LambdaQueryWrapper<TradeOrder>().eq(TradeOrder::getOrderNo, orderNo));
        if (order == null) throw new BizException("RESOURCE_NOT_FOUND", "订单不存在");
        BigDecimal amount;
        try { amount = new BigDecimal(parameters.get("total_amount")); }
        catch (RuntimeException ex) { throw conflict("支付宝通知金额无效"); }
        if (amount.compareTo(order.getOrderAmount()) != 0) throw conflict("支付宝通知金额不匹配");
        String tradeStatus = parameters.get("trade_status");
        if ("TRADE_SUCCESS".equals(tradeStatus) || "TRADE_FINISHED".equals(tradeStatus)) {
            LocalDateTime paidAt;
            try { paidAt = LocalDateTime.parse(parameters.get("gmt_payment"), DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")); }
            catch (RuntimeException ex) { throw conflict("支付宝支付时间无效"); }
            confirmPayment(order.getId(), new PaymentResult(PaymentState.PAID, orderNo, parameters.get("trade_no"), amount, paidAt));
        } else if ("TRADE_CLOSED".equals(tradeStatus)) closeLocal(order.getId(), "支付宝交易已关闭");
    }

    private void confirmPayment(long id, PaymentResult result) {
        boolean autoRefund = Boolean.TRUE.equals(tx.execute(status -> {
            TradeOrder order = lock(id);
            if (!order.getOrderNo().equals(result.orderNo()) || result.amount() == null
                    || order.getOrderAmount().compareTo(result.amount()) != 0
                    || result.tradeNo() == null || result.tradeNo().isBlank()) throw conflict("支付宝交易信息不匹配");
            if (PaymentStatus.PAID.name().equals(order.getPaymentStatus())) {
                if (!Objects.equals(order.getAlipayTradeNo(), result.tradeNo())) throw conflict("支付宝交易号不匹配");
                return false; // 成功通知重放不能重开已退款或已完成订单。
            }
            boolean shouldRefund = OrderStatus.CLOSED.name().equals(order.getOrderStatus())
                    || "买家取消处理中".equals(order.getCloseReason())
                    || (result.paidAt() != null && result.paidAt().isAfter(order.getPaymentDeadlineAt()));
            order.setPaymentStatus(PaymentStatus.PAID.name()); order.setAlipayTradeNo(result.tradeNo());
            order.setPaidAt(result.paidAt() == null ? now() : result.paidAt());
            order.setOrderStatus(OrderStatus.WAITING_HANDOVER.name()); order.setClosedAt(null); order.setCloseReason(null);
            if (shouldRefund) {
                // 用户取消后旧支付页面仍可能收到迟到付款，原路退款而非恢复正常履约。
                order.setRefundStatus(RefundStatus.PROCESSING.name());
                order.setRefundNo("REFUND_" + order.getOrderNo()); order.setRefundReason("已关闭订单收到付款，自动退款");
            }
            store(order);
            if (!shouldRefund) events.publishEvent(new NoticeEvents.Order(order, ORDER_PAID));
            return shouldRefund;
        }));
        if (autoRefund) {
            TradeOrder order = require(id);
            settleRefund(order, alipay.refund(order));
        }
    }

    private void closeUnpaid(long id, String reason, boolean expiredOnly) {
        TradeOrder initial = tx.execute(status -> {
            TradeOrder order = lock(id);
            if (OrderStatus.PENDING_PAYMENT.name().equals(order.getOrderStatus())
                    && (!expiredOnly || !order.getPaymentDeadlineAt().isAfter(now()))) {
                order.setCloseReason(reason + "处理中"); store(order);
            }
            return order;
        });
        if (!OrderStatus.PENDING_PAYMENT.name().equals(initial.getOrderStatus())
                || (expiredOnly && initial.getPaymentDeadlineAt().isAfter(now()))) return;
        PaymentResult result = alipay.query(initial.getOrderNo());
        if (result.state() == PaymentState.PAID) { confirmPayment(id, result); return; }
        if (result.state() == PaymentState.UNKNOWN) throw new BizException("PAYMENT_RESULT_PENDING", "支付结果待确认，请稍后重试");
        if (result.state() == PaymentState.WAITING && !alipay.close(initial.getOrderNo())) {
            result = alipay.query(initial.getOrderNo());
            if (result.state() == PaymentState.PAID) { confirmPayment(id, result); return; }
            if (result.state() != PaymentState.CLOSED) throw new BizException("PAYMENT_RESULT_PENDING", "关单结果待确认，请稍后重试");
        }
        // NOT_FOUND表示尚未创建渠道交易；迟到付款仍由验签通知自动退款兜底。
        closeLocal(id, reason);
    }

    private void closeLocal(long id, String reason) {
        tx.executeWithoutResult(status -> {
            TradeOrder order = lock(id);
            if (!OrderStatus.PENDING_PAYMENT.name().equals(order.getOrderStatus())
                    || !PaymentStatus.UNPAID.name().equals(order.getPaymentStatus())) return;
            order.setOrderStatus(OrderStatus.CLOSED.name()); order.setPaymentStatus(PaymentStatus.CLOSED.name());
            order.setClosedAt(now()); order.setCloseReason(reason); store(order);
            events.publishEvent(new NoticeEvents.Order(order, ORDER_CANCELLED, reason));
        });
    }

    @Override
    public boolean expireOne(long id) {
        try {
            closeUnpaid(id, "支付超时", true);
            TradeOrder order = require(id);
            return OrderStatus.CLOSED.name().equals(order.getOrderStatus()) && "支付超时".equals(order.getCloseReason());
        } catch (BizException ex) {
            log.warn("超时订单暂未关闭，orderId={}, code={}", id, ex.getErrorCode()); return false;
        }
    }

    private TradeOrder require(long id) {
        TradeOrder order = getById(id); if (order == null) throw new BizException("RESOURCE_NOT_FOUND", "订单不存在"); return order;
    }
    private TradeOrder lock(long id) {
        TradeOrder order = getBaseMapper().selectForUpdate(id);
        if (order == null) throw new BizException("RESOURCE_NOT_FOUND", "订单不存在"); return order;
    }
    private void store(TradeOrder order) {
        if (!updateById(order)) throw conflict("订单状态已变化，请刷新后重试");
    }
    private LocalDateTime now() { return LocalDateTime.now(ZoneId.of("Asia/Shanghai")).withNano(0); }
    private BizException conflict(String message) { return new BizException("RESOURCE_CONFLICT", message); }
    private OrderVO view(TradeOrder order) {
        ItemSnapshot s = snapshots.selectOne(new LambdaQueryWrapper<ItemSnapshot>().eq(ItemSnapshot::getOrderId, order.getId()));
        ItemSnapshotVO snapshot = s == null ? null : ItemSnapshotVO.builder().id(s.getId()).title(s.getTitle())
                .description(s.getDescription()).price(s.getPrice()).categoryName(s.getCategoryName())
                .conditionLevel(s.getConditionLevel()).imageUrls(s.getImageUrls()).createdAt(s.getCreatedAt()).build();
        return OrderVO.builder().id(order.getId()).orderNo(order.getOrderNo()).itemId(order.getItemId())
                .itemTitle(order.getItemTitle()).itemDescription(order.getItemDescription()).itemImageUrls(order.getItemImageUrls())
                .itemPrice(order.getItemPrice()).buyerId(order.getBuyerId()).sellerId(order.getSellerId()).orderAmount(order.getOrderAmount())
                .meetupLocation(order.getMeetupLocation()).orderStatus(order.getOrderStatus()).paymentStatus(order.getPaymentStatus())
                .alipayTradeNo(order.getAlipayTradeNo()).paymentDeadlineAt(order.getPaymentDeadlineAt()).paidAt(order.getPaidAt())
                .refundStatus(order.getRefundStatus()).refundNo(order.getRefundNo()).refundReason(order.getRefundReason()).refundedAt(order.getRefundedAt())
                .completedAt(order.getCompletedAt()).closedAt(order.getClosedAt()).closeReason(order.getCloseReason())
                .createdAt(order.getCreatedAt()).updatedAt(order.getUpdatedAt()).snapshot(snapshot).build();
    }
}
