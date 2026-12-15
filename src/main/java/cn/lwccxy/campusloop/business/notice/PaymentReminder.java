package cn.lwccxy.campusloop.business.notice;

import cn.lwccxy.campusloop.business.trade.mapper.TradeOrderMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;

@Component
@RequiredArgsConstructor
public class PaymentReminder {
    private final JdbcTemplate db;
    private final TradeOrderMapper orders;
    private final ApplicationEventPublisher events;
    @Value("${campusloop.notice.reminder-minutes:5}")
    private int minutes;
    @Value("${campusloop.notice.system-user-id:10}")
    private long sender;

    @Scheduled(fixedDelay = 30000)
    @Transactional
    public void scan() {
        LocalDateTime now = LocalDateTime.now(ZoneId.of("Asia/Shanghai"));
        var ids = db.queryForList("""
                SELECT o.id FROM trade_order o WHERE order_status='PENDING_PAYMENT' AND payment_status='UNPAID'
                AND close_reason IS NULL AND payment_deadline_at>? AND payment_deadline_at<=?
                AND NOT EXISTS (SELECT 1 FROM chat_message m WHERE m.receiver_id=o.buyer_id
                    AND m.sender_id=? AND m.message_type='NOTICE'
                    AND m.client_message_id=CONCAT('ORDER_PAYMENT_EXPIRING_',o.id))
                ORDER BY payment_deadline_at LIMIT 100
                """, Long.class, now, now.plusMinutes(minutes), sender);
        for (long id : ids) {
            var order = orders.selectById(id);
            if (order != null) events.publishEvent(new NoticeEvents.Order(order, NoticeType.ORDER_PAYMENT_EXPIRING));
        }
    }
}
