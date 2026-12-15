package cn.lwccxy.campusloop.ai.controller;

import cn.lwccxy.campusloop.ai.domain.dto.ConversationCreateRequest;
import cn.lwccxy.campusloop.ai.domain.dto.ConversationRenameRequest;
import cn.lwccxy.campusloop.ai.domain.entity.AiConversation;
import cn.lwccxy.campusloop.ai.domain.vo.AiMessagePage;
import cn.lwccxy.campusloop.ai.service.AiConversationService;
import cn.lwccxy.campusloop.ai.service.ChatAgentPipeline;
import cn.lwccxy.campusloop.common.response.PageResponse;
import cn.lwccxy.campusloop.common.response.Response;
import cn.lwccxy.campusloop.common.security.CurrentUserContext;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/** AI 会话管理和历史消息接口；所有操作由登录态确定归属用户。 */
@Validated
@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiConversationController {
    private final AiConversationService conversations;
    private final ChatAgentPipeline pipeline;
    private final CurrentUserContext currentUser;

    /** 显式创建会话并返回真实 ID，前端不使用猜测的 ID 发起聊天。 */
    @PostMapping("/conversations")
    public Response<AiConversation> create(@Valid @RequestBody ConversationCreateRequest form) {
        return Response.success(conversations.create(currentUser.requireUserId(), form.title()));
    }

    /**
     * 查询会话列表
     * @param pageNo
     * @param pageSize
     * @return
     */
    @GetMapping("/conversations")
    public PageResponse<AiConversation> list(@RequestParam(defaultValue = "1") @Min(1) int pageNo,
                                             @RequestParam(defaultValue = "20") @Min(1) @Max(100) int pageSize) {
        return conversations.list(currentUser.requireUserId(), pageNo, pageSize);
    }

    /** 删除当前用户的指定会话及其全部关联消息。 */
    @DeleteMapping("/conversations/{conversationId}")
    public Response<Void> delete(@PathVariable @Positive long conversationId) {
        conversations.delete(currentUser.requireUserId(), conversationId);
        return Response.success();
    }

    /**
     * 查询指定会话下的消息列表
     * @param conversationId
     * @param beforeId
     * @param size
     * @return
     */
    @GetMapping("/conversations/{conversationId}/messages")
    public Response<AiMessagePage> messages(@PathVariable @Positive long conversationId,
            @RequestParam(required = false) @Positive Long beforeId,
            @RequestParam(defaultValue = "30") @Min(1) @Max(100) int size) {
        return Response.success(conversations.messages(currentUser.requireUserId(), conversationId, beforeId, size));
    }
}
