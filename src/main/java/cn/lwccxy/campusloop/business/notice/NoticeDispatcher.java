package cn.lwccxy.campusloop.business.notice;

import cn.lwccxy.campusloop.business.chat.domain.entity.ChatMessage;
import cn.lwccxy.campusloop.business.chat.domain.vo.ChatMessageVO;
import cn.lwccxy.campusloop.business.chat.mapper.*;
import cn.lwccxy.campusloop.business.chat.websocket.*;
import com.alibaba.fastjson2.JSON;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.*;
import org.springframework.transaction.support.TransactionTemplate;
import java.time.*;
import java.util.concurrent.*;

/** 复用会话锁和消息唯一键。消息和会话摘要原子提交后再推送正式帧。 */
@Component
@RequiredArgsConstructor
@Slf4j
public class NoticeDispatcher {
    private final JdbcTemplate db;
    private final PlatformTransactionManager transactions;
    private final ChatConversationMapper conversations;
    private final ChatMessageMapper messages;
    private final ChatSessionRegistry sessions;
    @Value("${campusloop.notice.system-user-id:10}")
    private long sender;
    void send(String key, long receiver, NoticeType type, String content, Map<String, Object> extra) {
        if (!exists("SELECT COUNT(*) FROM sys_user WHERE id=? AND role='SYSTEM' AND account_status='ACTIVE'", sender))
            throw new IllegalStateException("通知账号 " + sender + " 缺失、停用或角色不符");
        if (receiver == sender || !exists("SELECT COUNT(*) FROM sys_user WHERE id=? AND role NOT IN ('AI','SYSTEM')", receiver)) return;
        if (type == NoticeType.ORDER_PAYMENT_EXPIRING && !exists("""
                SELECT COUNT(*) FROM trade_order WHERE id=? AND buyer_id=? AND order_status='PENDING_PAYMENT'
                AND payment_status='UNPAID' AND close_reason IS NULL AND payment_deadline_at>?
                """, extra.get("bizId"), receiver, LocalDateTime.now(ZoneId.of("Asia/Shanghai")))) return;

        var tx = new TransactionTemplate(transactions);
        tx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        var saved = tx.execute(status -> deliver(key, receiver, type, content, extra));
        if (saved != null) push(saved, "MESSAGE");
    }

    private boolean exists(String sql, Object... args) {
        return db.queryForObject(sql, Integer.class, args) > 0;
    }

    private ChatMessageVO deliver(String key, long receiver, NoticeType type, String content, Map<String, Object> extra) {
        long low = Math.min(sender, receiver), high = Math.max(sender, receiver);
        conversations.ensurePair(low, high);
        long conversation = conversations.findPairForUpdate(low, high).getId();
        if (messages.findClient(conversation, sender, key) != null) return null;
        ChatMessage msg = new ChatMessage();
        msg.setConversationId(conversation);
        msg.setSenderId(sender);
        msg.setReceiverId(receiver);
        msg.setClientMessageId(key);
        msg.setMessageType("NOTICE");
        msg.setContent(content);
        msg.setNoticeType(type.name());
        msg.setExtra(JSON.toJSONString(extra));
        msg.setCreatedAt(LocalDateTime.now().truncatedTo(java.time.temporal.ChronoUnit.MICROS));
        push(view(msg, extra), "NOTICE_PREVIEW");
        if (messages.insert(msg) != 1 || conversations.updateLast(conversation, msg.getId(), msg.getCreatedAt()) != 1)
            throw new IllegalStateException("保存系统消息失败");
        return view(msg, extra);
    }

    private ChatMessageVO view(ChatMessage msg, Map<String, Object> extra) {
        return new ChatMessageVO(msg.getId(), msg.getConversationId(), sender, msg.getReceiverId(), msg.getClientMessageId(),
                "NOTICE", msg.getContent(), null, null, msg.getCreatedAt(), null, msg.getNoticeType(), extra);
    }

    // 慢连接最多占用 500ms，任何推送异常均不影响正式消息入库。
    private void push(ChatMessageVO msg, String type) {
        if (!sessions.hasConnections(msg.receiverId())) return;
        var attempt = new FutureTask<Void>(() -> sessions.broadcast(msg.receiverId(), ChatFrame.of(type, msg)), null);
        Thread.startVirtualThread(attempt);
        try { attempt.get(500, TimeUnit.MILLISECONDS); }
        catch (Exception ex) {
            attempt.cancel(true);
            if (ex instanceof InterruptedException) Thread.currentThread().interrupt();
            log.warn("通知 {} {} 推送未完成，客户端可补拉", msg.clientMessageId(), type);
        }
    }
}
