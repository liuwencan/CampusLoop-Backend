package cn.lwccxy.campusloop.business.chat.websocket;

import cn.lwccxy.campusloop.business.chat.domain.dto.*;
import cn.lwccxy.campusloop.business.chat.service.ChatService;
import cn.lwccxy.campusloop.common.exception.BizException;
import cn.lwccxy.campusloop.common.security.RateLimitService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.*;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.time.Duration;

@Slf4j
@Component
@RequiredArgsConstructor
public class ChatWebSocketHandler extends TextWebSocketHandler {
    private final ChatService chat;
    private final ChatSessionRegistry sessions;
    private final RateLimitService limits;
    private final ObjectMapper json;

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        session.setTextMessageSizeLimit(32 * 1024);
        sessions.register(session);
        sessions.reply(session, ChatFrame.of("READY", null));
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        String requestId = null;
        if (!sessions.authenticated(session)) {
            sessions.close(session, CloseStatus.POLICY_VIOLATION);
            return;
        }
        sessions.touch(session);
        try {
            long userId = sessions.userId(session);
            limits.check("campusloop:chat:ws-frame:" + userId, 240, Duration.ofMinutes(1));
            JsonNode frame = json.readTree(message.getPayload());
            if (frame == null || !frame.isObject()) throw invalid();
            JsonNode requestNode = frame.get("requestId");
            if (requestNode != null && (!requestNode.isTextual() || requestNode.asText().length() > 64)) throw invalid();
            requestId = requestNode == null ? null : requestNode.asText();
            String type = frame.path("type").asText();
            if ("PING".equals(type)) {
                sessions.reply(session, ChatFrame.reply("PONG", requestId, null));
                return;
            }
            if (!"SEND".equals(type) && !"READ".equals(type)) throw invalid();
            JsonNode conversation = frame.path("conversationId");
            if (!conversation.isIntegralNumber() || !conversation.canConvertToLong()
                    || conversation.asLong() <= 0) throw invalid();
            JsonNode data = frame.get("data");
            if (data == null || !data.isObject()) throw invalid();
            Object result = "SEND".equals(type)
                    ? chat.send(userId, conversation.asLong(), json.treeToValue(data, MessageSendRequest.class))
                    : chat.read(userId, conversation.asLong(), json.treeToValue(data, MessageReadRequest.class));
            sessions.reply(session, ChatFrame.reply("ACK", requestId, result));
        } catch (BizException ex) {
            sessions.reply(session, ChatFrame.error(requestId, ex.getErrorCode(), ex.getErrorMessage()));
        } catch (JsonProcessingException | IllegalArgumentException ex) {
            sessions.reply(session, ChatFrame.error(requestId, "INVALID_ARGUMENT", "WebSocket消息格式错误"));
        } catch (RuntimeException ex) {
            log.error("Chat WebSocket command failed", ex);
            sessions.reply(session, ChatFrame.error(requestId, "INTERNAL_ERROR", "服务暂不可用，请使用原消息ID重试"));
        }
    }

    @Override
    protected void handleBinaryMessage(WebSocketSession session, BinaryMessage message) {
        sessions.close(session, CloseStatus.NOT_ACCEPTABLE);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sessions.remove(session);
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        sessions.close(session, CloseStatus.SERVER_ERROR);
    }

    private BizException invalid() {
        return new BizException("INVALID_ARGUMENT", "WebSocket消息格式错误");
    }
}
