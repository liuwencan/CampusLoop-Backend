package cn.lwccxy.campusloop.business.chat;

import cn.dev33.satoken.stp.StpUtil;
import cn.lwccxy.campusloop.business.chat.service.ChatService;
import cn.lwccxy.campusloop.business.chat.websocket.ChatSocketAuthService;
import cn.lwccxy.campusloop.common.exception.BizException;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.data.redis.core.*;

import java.time.Duration;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ChatSocketAuthServiceTest {
    @Test
    @SuppressWarnings("unchecked")
    void ticketIsShortLivedConsumedOnceAndLoginIsRechecked() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ValueOperations<String, String> values = mock(ValueOperations.class);
        ChatService chat = mock(ChatService.class);
        when(redis.opsForValue()).thenReturn(values);
        Map<String, String> store = new HashMap<>();
        doAnswer(call -> {
            store.put(call.getArgument(0), call.getArgument(1));
            assertEquals(Duration.ofSeconds(30), call.getArgument(2));
            return null;
        }).when(values).set(anyString(), anyString(), any(Duration.class));
        when(values.getAndDelete(anyString())).thenAnswer(call -> store.remove(call.getArgument(0)));
        ChatSocketAuthService auth = new ChatSocketAuthService(redis, chat);
        try (MockedStatic<StpUtil> tokens = mockStatic(StpUtil.class)) {
            tokens.when(StpUtil::getTokenValue).thenReturn("long-lived-token");
            tokens.when(() -> StpUtil.getLoginIdByToken("long-lived-token")).thenReturn("1");
            var ticket = auth.issue(1);
            assertEquals(32, ticket.ticket().length());
            assertEquals("long-lived-token", auth.consume(ticket.ticket()));
            assertThrows(BizException.class, () -> auth.consume(ticket.ticket()));
            assertEquals(1, auth.authenticatedUser("long-lived-token"));
            tokens.when(() -> StpUtil.getLoginIdByToken("long-lived-token")).thenReturn(null);
            assertThrows(BizException.class, () -> auth.authenticatedUser("long-lived-token"));
            assertThrows(BizException.class, () -> auth.consume("not-a-ticket"));
        }
    }
}
