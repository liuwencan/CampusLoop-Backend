package cn.lwccxy.campusloop.business.chat.websocket;

import cn.dev33.satoken.stp.StpUtil;
import cn.lwccxy.campusloop.business.chat.domain.vo.WebSocketTicketVO;
import cn.lwccxy.campusloop.business.chat.service.ChatService;
import cn.lwccxy.campusloop.common.exception.BizException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.UUID;

/** 浏览器用30秒单次票据握手，避免把长期登录令牌放进WebSocket URL。 */
@Service
@RequiredArgsConstructor
public class ChatSocketAuthService {
    private static final String PREFIX = "campusloop:chat:ws-ticket:";
    private final StringRedisTemplate redis;
    private final ChatService chat;

    public WebSocketTicketVO issue(long userId) {
        String token = StpUtil.getTokenValue();
        if (authenticatedUser(token) != userId) throw unauthorized();
        String ticket = UUID.randomUUID().toString().replace("-", "");
        redis.opsForValue().set(PREFIX + ticket, token, Duration.ofSeconds(30));
        return new WebSocketTicketVO(ticket, 30, "/ws/chat");
    }

    public String consume(String ticket) {
        if (ticket == null || !ticket.matches("[a-f0-9]{32}")) throw unauthorized();
        String token = redis.opsForValue().getAndDelete(PREFIX + ticket);
        if (token == null) throw unauthorized();
        return token;
    }

    /** 每次处理帧和向客户端推送前重新校验原登录令牌。 */
    public long authenticatedUser(String token) {
        if (token == null || token.isBlank()) throw unauthorized();
        Object loginId = StpUtil.getLoginIdByToken(token);
        if (loginId == null) throw unauthorized();
        long userId;
        try {
            userId = Long.parseLong(loginId.toString());
        } catch (NumberFormatException ex) {
            throw unauthorized();
        }
        chat.requireActiveUser(userId);
        return userId;
    }

    private BizException unauthorized() {
        return new BizException("AUTH_NOT_LOGIN", "登录已失效，请重新登录");
    }
}
