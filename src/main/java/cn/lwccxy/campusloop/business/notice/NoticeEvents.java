package cn.lwccxy.campusloop.business.notice;

import cn.lwccxy.campusloop.business.item.domain.entity.TradeItem;
import cn.lwccxy.campusloop.business.trade.domain.entity.TradeOrder;

/** 业务事务成功提交后异步投递。 */
public final class NoticeEvents {
    private NoticeEvents() {}
    public sealed interface Event {}

    public record Review(TradeItem item, long reviewId, boolean approved, String reason) implements Event {}
    public record Removed(TradeItem item, String adminReason) implements Event {}
    public record Identity(long userId, long id, Integer version, boolean campus, boolean approved, String reason) implements Event {}
    public record Report(long userId, long id, String status, String reason) implements Event {}
    public record Restored(long userId, int version) implements Event {}
    public record Order(TradeOrder order, NoticeType type, String reason) implements Event {
        public Order(TradeOrder order, NoticeType type) { this(order, type, null); }
    }
    public record Announcement(String key, String title, String content,
                               java.util.Set<Long> recipients, long maxUserId) implements Event {}
}
