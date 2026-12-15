package cn.lwccxy.campusloop.business.chat.domain.dto;

import jakarta.validation.constraints.*;

/** 不接受前端指定发送人和接收人，身份由会话及登录态确定。 */
public record MessageSendRequest(
        @NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{1,64}") String clientMessageId,
        @NotBlank @Pattern(regexp = "TEXT|IMAGE|ITEM") String messageType,
        @Size(max = 4000) String content,
        @Positive Long itemId) {}
