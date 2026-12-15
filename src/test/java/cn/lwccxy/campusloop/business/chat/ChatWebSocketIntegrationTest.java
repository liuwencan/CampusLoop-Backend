package cn.lwccxy.campusloop.business.chat;

import cn.lwccxy.campusloop.business.chat.config.ChatWebSocketConfiguration;
import cn.lwccxy.campusloop.business.chat.domain.dto.*;
import cn.lwccxy.campusloop.business.chat.domain.vo.*;
import cn.lwccxy.campusloop.business.chat.service.ChatService;
import cn.lwccxy.campusloop.business.chat.websocket.*;
import cn.lwccxy.campusloop.common.exception.BizException;
import cn.lwccxy.campusloop.common.security.RateLimitService;
import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.*;

import java.net.URI;
import java.net.http.*;
import java.time.*;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** 使用真实嵌入式Tomcat和JDK WebSocket客户端验证升级、收发及会话清理。 */
@SpringBootTest(classes = ChatWebSocketIntegrationTest.Config.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"spring.config.location=optional:classpath:/chat-test-absent.yml",
                "spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration,"
                + "org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration,"
                + "org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration,"
                + "org.springframework.boot.autoconfigure.data.redis.RedisRepositoriesAutoConfiguration,"
                + "org.redisson.spring.starter.RedissonAutoConfigurationV2"})
class ChatWebSocketIntegrationTest {
    @Configuration
    @TestComponent
    @EnableAutoConfiguration
    @Import({ChatWebSocketConfiguration.class, ChatHandshakeInterceptor.class,
            ChatWebSocketHandler.class, ChatSessionRegistry.class})
    static class Config {
        @Bean ChatService chat() { return mock(ChatService.class); }
        @Bean ChatSocketAuthService auth() { return mock(ChatSocketAuthService.class); }
        @Bean RateLimitService limits() { return mock(RateLimitService.class); }
        @Bean org.springframework.data.redis.connection.RedisConnectionFactory redisConnectionFactory() {
            return mock(org.springframework.data.redis.connection.RedisConnectionFactory.class);
        }
    }
    @LocalServerPort int port;
    @Autowired ChatService chat;
    @Autowired ChatSocketAuthService auth;
    @Autowired ChatSessionRegistry registry;
    @Autowired ObjectMapper json;
    private HttpClient client;

    @BeforeEach
    void setup() {
        reset(chat, auth);
        when(auth.consume("good")).thenReturn("token");
        when(auth.consume("bad")).thenThrow(new BizException("AUTH_NOT_LOGIN", "expired"));
        when(auth.authenticatedUser("token")).thenReturn(1L);
        client = HttpClient.newHttpClient();
    }

    static class Inbox implements WebSocket.Listener {
        final BlockingQueue<String> frames = new LinkedBlockingQueue<>();
        final CompletableFuture<Integer> closed = new CompletableFuture<>();
        final StringBuilder buffer = new StringBuilder();
        @Override public void onOpen(WebSocket socket) { socket.request(1); }
        @Override public CompletionStage<?> onText(WebSocket socket, CharSequence data, boolean last) {
            buffer.append(data);
            if (last) { frames.add(buffer.toString()); buffer.setLength(0); }
            socket.request(1);
            return null;
        }
        @Override public CompletionStage<?> onClose(WebSocket socket, int status, String reason) {
            closed.complete(status);
            return null;
        }
    }

    private WebSocket connect(String ticket, Inbox inbox) {
        return client.newWebSocketBuilder().connectTimeout(Duration.ofSeconds(5))
                .buildAsync(URI.create("ws://localhost:" + port + "/ws/chat?ticket=" + ticket), inbox).join();
    }

    private JsonNode next(Inbox inbox) throws Exception {
        String frame = inbox.frames.poll(5, TimeUnit.SECONDS);
        assertNotNull(frame, "expected websocket frame");
        return json.readTree(frame);
    }

    @Test
    void rejectsUnauthenticatedHandshake() {
        CompletionException error = assertThrows(CompletionException.class, () -> connect("bad", new Inbox()));
        assertInstanceOf(WebSocketHandshakeException.class, error.getCause());
        assertEquals(401, ((WebSocketHandshakeException) error.getCause()).getResponse().statusCode());
    }

    @Test
    void noticeFramesReachEveryConnectedDevice() throws Exception {
        Inbox first = new Inbox(), second = new Inbox();
        WebSocket a = connect("good", first), b = connect("good", second);
        try {
            assertEquals("READY", next(first).path("type").asText());
            assertEquals("READY", next(second).path("type").asText());
            assertTrue(registry.hasConnections(1));
            for (String type : java.util.List.of("NOTICE_PREVIEW", "MESSAGE")) {
                var msg = new ChatMessageVO(type.equals("MESSAGE") ? 51L : null, 4L, 10L, 1L, "ITEM_REVIEW_7",
                        "NOTICE", "审核通过", null, null, LocalDateTime.now(), null, "ITEM_REVIEW_APPROVED",
                        java.util.Map.of("title", "商品审核通过"));
                registry.broadcast(1, ChatFrame.of(type, msg));
                for (Inbox inbox : java.util.List.of(first, second)) {
                    var frame = next(inbox);
                    assertEquals(type, frame.path("type").asText());
                    assertEquals("商品审核通过", frame.at("/data/extra/title").asText());
                    assertEquals(type.equals("MESSAGE"), frame.at("/data/id").isNumber());
                }
            }
        } finally { a.abort(); b.abort(); }
    }

    @Test
    void supportsSendReadHeartbeatAndValidationErrors() throws Exception {
        Inbox inbox = new Inbox();
        WebSocket socket = connect("good", inbox);
        try {
            assertEquals("READY", next(inbox).path("type").asText());
            socket.sendText("{\"type\":\"PING\",\"requestId\":\"ping1\"}", true).join();
            JsonNode pong = next(inbox);
            assertEquals("PONG", pong.path("type").asText());
            assertEquals("ping1", pong.path("requestId").asText());
            var sent = new ChatMessageVO(9L, 5L, 1L, 2L, "client1", "TEXT", "hello",
                    null, null, LocalDateTime.now(), null, null, null);
            when(chat.send(eq(1L), eq(5L), any())).thenReturn(sent);
            socket.sendText("{\"type\":\"SEND\",\"requestId\":\"r1\",\"conversationId\":5,"
                    + "\"data\":{\"clientMessageId\":\"client1\",\"messageType\":\"TEXT\",\"content\":\"hello\"}}", true).join();
            JsonNode ack = next(inbox);
            assertEquals("ACK", ack.path("type").asText());
            assertEquals(2, ack.path("data").path("receiverId").asInt());
            verify(chat).send(1L, 5L, new MessageSendRequest("client1", "TEXT", "hello", null));
            when(chat.read(eq(1L), eq(5L), any()))
                    .thenReturn(new ChatReadVO(5L, 1L, 9L, LocalDateTime.now(), 1));
            socket.sendText("{\"type\":\"READ\",\"requestId\":\"r2\",\"conversationId\":5,"
                    + "\"data\":{\"upToMessageId\":9}}", true).join();
            assertEquals("ACK", next(inbox).path("type").asText());
            socket.sendText("{broken", true).join();
            assertEquals("INVALID_ARGUMENT", next(inbox).path("errorCode").asText());
            when(chat.send(eq(1L), eq(99L), any()))
                    .thenThrow(new BizException("CHAT_CONVERSATION_NOT_FOUND", "会话不存在"));
            socket.sendText("{\"type\":\"SEND\",\"conversationId\":99,\"data\":{"
                    + "\"clientMessageId\":\"bad\",\"messageType\":\"TEXT\",\"content\":\"x\"}}", true).join();
            assertEquals("CHAT_CONVERSATION_NOT_FOUND", next(inbox).path("errorCode").asText());
        } finally {
            socket.sendClose(1000, "done").join();
        }
    }

    @Test
    void broadcastsToAllDevicesAndClosesRevokedLogin() throws Exception {
        Inbox first = new Inbox(), second = new Inbox();
        WebSocket a = connect("good", first), b = connect("good", second);
        try {
            next(first); next(second);
            registry.broadcast(1L, ChatFrame.of("MESSAGE", "persisted"));
            assertEquals("MESSAGE", next(first).path("type").asText());
            assertEquals("MESSAGE", next(second).path("type").asText());
            when(auth.authenticatedUser("token")).thenThrow(new BizException("AUTH_NOT_LOGIN", "revoked"));
            a.sendText("{\"type\":\"PING\"}", true).join();
            assertEquals(1008, first.closed.get(5, TimeUnit.SECONDS));
        } finally {
            a.abort(); b.abort();
        }
    }
}
