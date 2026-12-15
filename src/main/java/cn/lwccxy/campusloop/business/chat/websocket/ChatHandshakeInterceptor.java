package cn.lwccxy.campusloop.business.chat.websocket;

import cn.lwccxy.campusloop.common.exception.BizException;
import cn.lwccxy.campusloop.common.security.RateLimitService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.*;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.util.UriComponentsBuilder;
import java.time.Duration;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class ChatHandshakeInterceptor implements HandshakeInterceptor {
    public static final String USER_ID = "chatUserId";
    public static final String TOKEN = "chatToken";
    private final ChatSocketAuthService auth;
    private final RateLimitService limits;

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                   WebSocketHandler handler, Map<String, Object> attributes) {
        try {
            String ticket = UriComponentsBuilder.fromUri(request.getURI()).build().getQueryParams().getFirst("ticket");
            String token = auth.consume(ticket);
            long userId = auth.authenticatedUser(token);
            limits.check("campusloop:chat:handshake:" + userId, 30, Duration.ofMinutes(1));
            attributes.put(USER_ID, userId);
            attributes.put(TOKEN, token);
            return true;
        } catch (BizException ex) {
            response.setStatusCode("RATE_LIMITED".equals(ex.getErrorCode())
                    ? HttpStatus.TOO_MANY_REQUESTS : HttpStatus.UNAUTHORIZED);
            return false;
        } catch (RuntimeException ex) {
            response.setStatusCode(HttpStatus.SERVICE_UNAVAILABLE);
            return false;
        }
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                               WebSocketHandler handler, Exception exception) {}
}
