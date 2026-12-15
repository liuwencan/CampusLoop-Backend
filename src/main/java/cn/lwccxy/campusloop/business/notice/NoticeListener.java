package cn.lwccxy.campusloop.business.notice;

import cn.lwccxy.campusloop.business.item.domain.entity.TradeItem;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import java.util.*;
import java.util.concurrent.*;
import static cn.lwccxy.campusloop.business.notice.NoticeType.*;

/** 事务提交后处理业务事件。短暂故障只在内存中重试，已保存的收件人通过聊天唯一键去重。 */
@Component
@RequiredArgsConstructor
@Slf4j
public class NoticeListener {
    private final JdbcTemplate db;
    private final NoticeDispatcher dispatcher;
    private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor(
            Thread.ofPlatform().daemon().name("system-notice").factory());

    @PreDestroy
    void close() {
        worker.shutdownNow();
    }

    @TransactionalEventListener
    public void afterCommit(NoticeEvents.Event event) {
        worker.execute(() -> handle(event, 0));
    }

    private void handle(NoticeEvents.Event event, int attempt) {
        try {
            switch (event) {
                case NoticeEvents.Review e -> review(e);
                case NoticeEvents.Removed e -> removed(e);
                case NoticeEvents.Identity e -> identity(e);
                case NoticeEvents.Report e -> report(e);
                case NoticeEvents.Restored e -> restored(e);
                case NoticeEvents.Order e -> order(e);
                case NoticeEvents.Announcement e -> announce(e);
            }
        } catch (RuntimeException ex) {
            if (attempt < 2 && !worker.isShutdown()) {
                log.warn("系统通知 {} 失败，将重试", event.getClass().getSimpleName(), ex);
                worker.schedule(() -> handle(event, attempt + 1), attempt + 1, TimeUnit.SECONDS);
            } else {
                log.error("系统通知 {} 投递失败", event.getClass().getSimpleName(), ex);
            }
        }
    }

    private static Map<String, Object> card(NoticeType type, String biz, long id) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("title", type.title);
        data.put("level", type.level);
        data.put("bizType", biz);
        data.put("bizId", id);
        return data;
    }

    private static void action(Map<String, Object> data, String type, String text) {
        data.put("action", Map.of("type", type, "text", text, "targetId", data.get("bizId")));
    }

    private Map<String, Object> itemCard(NoticeType type, TradeItem item) {
        var data = card(type, "ITEM", item.getId());
        Map<String, Object> product = new LinkedHashMap<>();
        product.put("id", item.getId());
        product.put("title", item.getTitle());
        product.put("price", item.getPrice());
        db.queryForList("SELECT url FROM item_image WHERE item_id=? AND upload_verified=1 ORDER BY sort_order,id LIMIT 1",
                String.class, item.getId()).stream().findFirst().ifPresent(url -> product.put("coverUrl", url));
        data.put("item", product);
        return data;
    }

    private void review(NoticeEvents.Review e) {
        var item = e.item();
        var type = e.approved() ? ITEM_REVIEW_APPROVED : ITEM_REVIEW_REJECTED;
        var data = itemCard(type, item);
        data.put("reviewId", e.reviewId());
        if (!e.approved()) data.put("reason", e.reason());
        action(data, e.approved() ? "VIEW_MY_ITEM" : "EDIT_ITEM", e.approved() ? "查看商品" : "前往修改");
        dispatcher.send("ITEM_REVIEW_" + e.reviewId(), item.getSellerId(), type,
                "您发布的《" + item.getTitle() + (e.approved() ? "》已通过审核并上架。" : "》未通过审核，请修改后重新提交。"), data);
    }

    private void removed(NoticeEvents.Removed e) {
        var item = e.item();
        var data = itemCard(ITEM_FORCE_OFF_SHELF, item);
        data.put("reason", e.adminReason());
        action(data, "VIEW_MY_ITEM", "查看详情");
        dispatcher.send("OFF_" + item.getId() + "_" + item.getVersion(), item.getSellerId(), ITEM_FORCE_OFF_SHELF,
                "您发布的《" + item.getTitle() + "》已被平台下架。", data);
    }

    private void identity(NoticeEvents.Identity e) {
        var type = e.campus() ? (e.approved() ? CAMPUS_AUTH_APPROVED : CAMPUS_AUTH_REJECTED)
                : (e.approved() ? REAL_AUTH_APPROVED : REAL_AUTH_REJECTED);
        var data = card(type, e.campus() ? "CAMPUS_AUTH" : "REAL_AUTH", e.id());
        if (!e.approved()) data.put("reason", e.reason());
        action(data, e.campus() ? "VIEW_CAMPUS_AUTH" : "VIEW_REAL_AUTH", e.approved() ? "查看认证" : "重新认证");
        dispatcher.send(type + "_" + e.id() + "_" + e.version(), e.userId(), type,
                "您的" + type.title + (e.approved() ? "。" : "，请核对后重新提交。"), data);
    }

    private void report(NoticeEvents.Report e) {
        var data = card(REPORT_RESOLVED, "REPORT", e.id());
        data.put("status", e.status());
        data.put("reason", e.reason());
        action(data, "VIEW_REPORT", "查看处理结果");
        dispatcher.send("REPORT_" + e.id(), e.userId(), REPORT_RESOLVED,
                "RESOLVED".equals(e.status()) ? "您的举报已处理。" : "您的举报未获支持。", data);
    }

    private void restored(NoticeEvents.Restored e) {
        dispatcher.send("RESTORE_" + e.userId() + "_" + e.version(), e.userId(), ACCOUNT_UNBANNED,
                "您的账号已解除停用，可以正常使用。", card(ACCOUNT_UNBANNED, "USER", e.userId()));
    }

    private void order(NoticeEvents.Order e) {
        var order = e.order();
        var type = e.type();
        var data = card(type, "ORDER", order.getId());
        data.put("orderNo", order.getOrderNo());
        data.put("amount", order.getOrderAmount());
        var product = new LinkedHashMap<String, Object>();
        product.put("id", order.getItemId());
        product.put("title", order.getItemTitle());
        product.put("price", order.getItemPrice());
        if (order.getItemImageUrls() != null && !order.getItemImageUrls().isEmpty())
            product.put("coverUrl", order.getItemImageUrls().getFirst());
        data.put("item", product);
        if (e.reason() != null) data.put("reason", e.reason());
        if (type == ORDER_PAYMENT_EXPIRING) data.put("paymentDeadlineAt", order.getPaymentDeadlineAt().toString());
        String title = "《" + order.getItemTitle() + "》";
        String content = switch (type) {
            case ORDER_CREATED -> title + "已被下单，等待买家付款。";
            case ORDER_PAID -> title + "买家已付款，请联系买家安排交付。";
            case ORDER_CANCELLED -> title + "订单已取消。";
            case ORDER_COMPLETED -> title + "订单交易已完成。";
            case ORDER_PAYMENT_EXPIRING -> title + "即将超过付款期限，请及时付款。";
            case ORDER_REFUND_SUCCESS -> title + "订单已全额退款。";
            default -> throw new IllegalArgumentException("非订单通知");
        };
        action(data, "VIEW_ORDER", switch (type) {
            case ORDER_PAYMENT_EXPIRING -> "前往付款";
            case ORDER_REFUND_SUCCESS -> "查看退款详情";
            default -> "查看订单";
        });
        String key = type + "_" + order.getId();
        switch (type) {
            case ORDER_CANCELLED, ORDER_COMPLETED -> {
                dispatcher.send(key, order.getBuyerId(), type, "您购买的" + content, data);
                dispatcher.send(key, order.getSellerId(), type, "您出售的" + content, data);
            }
            case ORDER_PAYMENT_EXPIRING, ORDER_REFUND_SUCCESS ->
                dispatcher.send(key, order.getBuyerId(), type, content, data);
            default -> dispatcher.send(key, order.getSellerId(), type, content, data);
        }
    }

    private void announce(NoticeEvents.Announcement e) {
        Map<String, Object> data = Map.of("bizType", "ANNOUNCEMENT", "title", e.title(), "level", SYSTEM_ANNOUNCEMENT.level);
        if (!e.recipients().isEmpty()) {
            for (long uid : e.recipients()) dispatcher.send(e.key(), uid, SYSTEM_ANNOUNCEMENT, e.content(), data);
            return;
        }
        long cursor = 0;
        while (cursor < e.maxUserId()) {
            var ids = db.queryForList("""
                    SELECT id FROM sys_user WHERE id>? AND id<=? AND role='USER' AND account_status='ACTIVE'
                    ORDER BY id LIMIT 100
                    """, Long.class, cursor, e.maxUserId());
            if (ids.isEmpty()) break;
            for (long uid : ids) dispatcher.send(e.key(), uid, SYSTEM_ANNOUNCEMENT, e.content(), data);
            cursor = ids.getLast();
        }
    }
}
