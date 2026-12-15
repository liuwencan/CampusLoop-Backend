package cn.lwccxy.campusloop.ai.service;

import cn.lwccxy.campusloop.ai.controller.AiConversationController;
import cn.lwccxy.campusloop.ai.domain.entity.AiConversation;
import cn.lwccxy.campusloop.common.security.CurrentUserContext;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AiFrontendContractTest {
    @Test
    void createsConversationForAuthenticatedUserAndReturnsRealId() throws Exception {
        AiConversationService service = mock(AiConversationService.class);
        CurrentUserContext currentUser = mock(CurrentUserContext.class);
        when(currentUser.requireUserId()).thenReturn(12L);
        AiConversation row = new AiConversation();
        row.setId(357L);
        row.setUserId(12L);
        row.setTitle("买教材");
        when(service.create(12L, "买教材")).thenReturn(row);
        var mvc = MockMvcBuilders.standaloneSetup(new AiConversationController(
                service, mock(ChatAgentPipeline.class), currentUser)).build();
        mvc.perform(post("/api/ai/conversations").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"买教材\",\"userId\":999}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(357))
                .andExpect(jsonPath("$.data.userId").value(12));
        verify(service).create(12L, "买教材");
    }

    @Test
    void rejectsOversizedTitleBeforeCreatingConversation() throws Exception {
        AiConversationService service = mock(AiConversationService.class);
        var mvc = MockMvcBuilders.standaloneSetup(new AiConversationController(
                service, mock(ChatAgentPipeline.class), mock(CurrentUserContext.class))).build();
        mvc.perform(post("/api/ai/conversations").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"" + "a".repeat(201) + "\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void bothStreamEntryPointsUseThirtyMinuteLifetime() {
        assertEquals(1_800_000L, ChatAgentPipeline.SSE_TIMEOUT_MS);
    }
}
