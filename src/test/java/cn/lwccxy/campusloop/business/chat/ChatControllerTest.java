package cn.lwccxy.campusloop.business.chat;

import cn.lwccxy.campusloop.business.chat.controller.ChatController;
import cn.lwccxy.campusloop.business.chat.domain.dto.*;
import cn.lwccxy.campusloop.business.chat.domain.vo.*;
import cn.lwccxy.campusloop.business.chat.service.ChatService;
import cn.lwccxy.campusloop.business.chat.websocket.ChatSocketAuthService;
import cn.lwccxy.campusloop.common.exception.BizException;
import cn.lwccxy.campusloop.common.security.CurrentUserContext;
import cn.lwccxy.campusloop.config.GlobalExceptionHandler;
import org.junit.jupiter.api.*;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ChatControllerTest {
    private ChatService chat;
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        chat = mock(ChatService.class);
        CurrentUserContext user = mock(CurrentUserContext.class);
        when(user.requireUserId()).thenReturn(1L);
        mvc = MockMvcBuilders.standaloneSetup(new ChatController(chat, mock(ChatSocketAuthService.class), user))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    @Test
    void validatesMessagePayloadBeforeServiceCall() throws Exception {
        mvc.perform(post("/api/business/chat/conversations/5/messages")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"messageType\":\"TEXT\",\"content\":\"missing client ID\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_ARGUMENT"));
        verifyNoInteractions(chat);
    }

    @Test
    void forwardsSendUsingAuthenticatedIdentity() throws Exception {
        mvc.perform(post("/api/business/chat/conversations/5/messages")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"clientMessageId\":\"c1\",\"messageType\":\"TEXT\",\"content\":\"hello\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
        verify(chat).send(1L, 5L, new MessageSendRequest("c1", "TEXT", "hello", null));
    }

    @Test
    void forwardsCursorAndUnreadQueries() throws Exception {
        mvc.perform(get("/api/business/chat/conversations/5/messages").param("afterId", "100").param("size", "30"))
                .andExpect(status().isOk());
        verify(chat).messages(1L, 5L, null, 100L, 30);
        when(chat.unread(1L)).thenReturn(new UnreadCountVO(3));
        mvc.perform(get("/api/business/chat/unread-count"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.unreadCount").value(3));
    }

    @Test
    void mapsUnauthorizedResourceAccessTo404() throws Exception {
        when(chat.conversation(1L, 5L)).thenThrow(new BizException("CHAT_CONVERSATION_NOT_FOUND", "会话不存在"));
        mvc.perform(get("/api/business/chat/conversations/5"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("CHAT_CONVERSATION_NOT_FOUND"));
    }
}
