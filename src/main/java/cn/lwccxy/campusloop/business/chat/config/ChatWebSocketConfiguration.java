package cn.lwccxy.campusloop.business.chat.config;

import cn.lwccxy.campusloop.business.chat.websocket.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.*;

/** HTTP API沿用Sa-Token；WebSocket升级请求通过单次票据单独认证。 */
@Configuration
@EnableWebSocket
public class ChatWebSocketConfiguration implements WebSocketConfigurer {
    private final ChatWebSocketHandler handler;
    private final ChatHandshakeInterceptor handshake;
    private final String[] allowedOrigins;

    public ChatWebSocketConfiguration(ChatWebSocketHandler handler, ChatHandshakeInterceptor handshake,
            @Value("${campusloop.chat.allowed-origins:http://localhost:5173,http://127.0.0.1:5173,http://localhost:3000,http://127.0.0.1:3000}")
            String[] allowedOrigins) {
        this.handler = handler;
        this.handshake = handshake;
        this.allowedOrigins = allowedOrigins;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(handler, "/ws/chat")
                .addInterceptors(handshake)
                .setAllowedOrigins(allowedOrigins);
    }
}
