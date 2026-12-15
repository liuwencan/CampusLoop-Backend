package cn.lwccxy.campusloop.business.chat.controller;

import cn.lwccxy.campusloop.business.chat.domain.dto.*;
import cn.lwccxy.campusloop.business.chat.domain.vo.*;
import cn.lwccxy.campusloop.business.chat.service.ChatService;
import cn.lwccxy.campusloop.business.chat.websocket.ChatSocketAuthService;
import cn.lwccxy.campusloop.common.response.*;
import cn.lwccxy.campusloop.common.security.CurrentUserContext;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@Validated
@RestController
@RequestMapping("/api/business/chat")
@RequiredArgsConstructor
public class ChatController {
    private final ChatService chat;
    private final ChatSocketAuthService socketAuth;
    private final CurrentUserContext currentUser;

    @PostMapping("/conversations")
    public Response<ConversationOpenVO> open(@Valid @RequestBody ConversationCreateRequest request) {
        return Response.success(chat.open(currentUser.requireUserId(), request));
    }

    @GetMapping("/conversations")
    public PageResponse<ChatConversationVO> conversations(
            @RequestParam(defaultValue = "1") @Min(1) int pageNo,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int pageSize) {
        return chat.conversations(currentUser.requireUserId(), pageNo, pageSize);
    }

    @GetMapping("/conversations/{id}")
    public Response<ChatConversationVO> conversation(@PathVariable @Positive long id) {
        return Response.success(chat.conversation(currentUser.requireUserId(), id));
    }

    @GetMapping("/conversations/{id}/messages")
    public Response<MessageCursorVO> messages(@PathVariable @Positive long id,
            @RequestParam(required = false) @Positive Long beforeId,
            @RequestParam(required = false) @Positive Long afterId,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return Response.success(chat.messages(currentUser.requireUserId(), id, beforeId, afterId, size));
    }

    @PostMapping("/conversations/{id}/messages")
    public Response<ChatMessageVO> send(@PathVariable @Positive long id,
                                       @Valid @RequestBody MessageSendRequest request) {
        return Response.success(chat.send(currentUser.requireUserId(), id, request));
    }

    @PutMapping("/conversations/{id}/read")
    public Response<ChatReadVO> read(@PathVariable @Positive long id,
                                    @Valid @RequestBody MessageReadRequest request) {
        return Response.success(chat.read(currentUser.requireUserId(), id, request));
    }

    @GetMapping("/unread-count")
    public Response<UnreadCountVO> unread() {
        return Response.success(chat.unread(currentUser.requireUserId()));
    }

    @PostMapping("/ws-ticket")
    public Response<WebSocketTicketVO> ticket() {
        return Response.success(socketAuth.issue(currentUser.requireUserId()));
    }
}
