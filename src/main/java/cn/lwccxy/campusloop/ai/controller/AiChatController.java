package cn.lwccxy.campusloop.ai.controller;

import cn.dev33.satoken.stp.StpUtil;
import cn.lwccxy.campusloop.ai.domain.dto.ChatInterruptDTO;
import cn.lwccxy.campusloop.ai.domain.dto.ChatRequestDTO;
import cn.lwccxy.campusloop.ai.domain.dto.ChatResumeDTO;
import cn.lwccxy.campusloop.ai.service.ChatAgentPipeline;
import cn.lwccxy.campusloop.common.response.Response;
import cn.lwccxy.campusloop.common.security.CurrentUserContext;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** AI 对话执行接口：流式回复、停止生成和本轮执行状态。 */
@Validated
@RestController
@RequestMapping("/api/ai/chat")
@RequiredArgsConstructor
public class AiChatController {
    private final ChatAgentPipeline pipeline;

    /** POST SSE 支持 JSON 请求体和 Authorization；前端使用 fetch 读取命名事件。 */
    @PostMapping(produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter send(@RequestBody ChatRequestDTO form) {
        long userId = StpUtil.getLoginIdAsLong();
        return pipeline.execute(userId, form.getConversationId(), form.getQuestion());
    }

    @PostMapping("/interrupt")
    public Response<Void> interrupt(@RequestBody ChatInterruptDTO chatInterruptDTO) {
        long userId = StpUtil.getLoginIdAsLong();
        pipeline.interrupt(userId, chatInterruptDTO.getConversationId());
        return Response.success();
    }

    /** 接收用户对智能体澄清问题的回答，并恢复同一会话的流式对话。 */
    @PostMapping(value = "/resume", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter resume(@RequestBody ChatResumeDTO form) {
        long userId = StpUtil.getLoginIdAsLong();
        return pipeline.resume(userId, form.getConversationId(), form.getToolCallId(), form.getAnswer());
    }

}
