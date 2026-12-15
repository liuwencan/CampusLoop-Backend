package cn.lwccxy.campusloop.business.chat.websocket;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.*;

/** 只有事务成功提交后才能推送，推送失败不改变已持久化事实。 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ChatPushListener {
    private final ChatSessionRegistry sessions;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCommitted(ChatPushEvent event) {
        try {
            sessions.broadcast(event.firstUserId(), event.frame());
            sessions.broadcast(event.secondUserId(), event.frame());
        } catch (RuntimeException ex) {
            log.warn("Chat push failed after commit; clients can recover through history", ex);
        }
    }
}
