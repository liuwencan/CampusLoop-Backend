package cn.lwccxy.campusloop.business.chat.websocket;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.*;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** 支持同一用户多个设备在线；慢连接断开后使用HTTP补拉。 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ChatSessionRegistry {
    private final ObjectMapper json;
    private final ChatSocketAuthService auth;
    private final Map<Long, Map<String, Connection>> sessions = new ConcurrentHashMap<>();

    private static final class Connection {
        final WebSocketSession session;
        volatile long lastSeen = System.currentTimeMillis();
        Connection(WebSocketSession session) {
            this.session = new ConcurrentWebSocketSessionDecorator(session, 3000, 256 * 1024);
        }
    }

    public void register(WebSocketSession session) {
        long userId = userId(session);
        sessions.compute(userId, (id, connections) -> {
            if (connections == null) connections = new ConcurrentHashMap<>();
            connections.put(session.getId(), new Connection(session));
            return connections;
        });
    }

    public void remove(WebSocketSession session) {
        sessions.computeIfPresent(userId(session), (id, connections) -> {
            connections.remove(session.getId());
            return connections.isEmpty() ? null : connections;
        });
    }

    public void touch(WebSocketSession session) {
        Connection connection = connection(session);
        if (connection != null) connection.lastSeen = System.currentTimeMillis();
    }

    public boolean authenticated(WebSocketSession session) {
        try {
            String token = (String) session.getAttributes().get(ChatHandshakeInterceptor.TOKEN);
            return auth.authenticatedUser(token) == userId(session);
        } catch (RuntimeException ex) {
            return false;
        }
    }

    public void reply(WebSocketSession session, ChatFrame frame) {
        Connection connection = connection(session);
        if (connection != null) send(connection, frame);
    }

    public boolean hasConnections(long userId) {
        return sessions.containsKey(userId);
    }

    public void broadcast(long userId, ChatFrame frame) {
        Map<String, Connection> connections = sessions.get(userId);
        if (connections != null) connections.values().forEach(connection -> send(connection, frame));
    }

    private void send(Connection connection, ChatFrame frame) {
        WebSocketSession session = connection.session;
        if (!authenticated(session)) {
            close(session, CloseStatus.POLICY_VIOLATION);
            return;
        }
        try {
            session.sendMessage(new TextMessage(json.writeValueAsString(frame)));
        } catch (JsonProcessingException ex) {
            log.error("Failed to serialize chat event", ex);
        } catch (IOException | RuntimeException ex) {
            close(session, CloseStatus.SESSION_NOT_RELIABLE);
        }
    }

    @Scheduled(fixedDelay = 30000)
    public void expireConnections() {
        long now = System.currentTimeMillis();
        sessions.values().forEach(connections -> connections.values().forEach(connection -> {
            if (now - connection.lastSeen > 90000 || !authenticated(connection.session)) {
                close(connection.session, CloseStatus.POLICY_VIOLATION);
            }
        }));
    }

    public void close(WebSocketSession session, CloseStatus status) {
        remove(session);
        try {
            if (session.isOpen()) session.close(status);
        } catch (IOException ignored) {
            // Already disconnected; persisted messages remain available through HTTP.
        }
    }

    public long userId(WebSocketSession session) {
        return (Long) session.getAttributes().get(ChatHandshakeInterceptor.USER_ID);
    }

    private Connection connection(WebSocketSession session) {
        Map<String, Connection> connections = sessions.get(userId(session));
        return connections == null ? null : connections.get(session.getId());
    }
}
