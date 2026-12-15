package cn.lwccxy.campusloop.business.chat.domain.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** 只标记客户端已经展示到的消息，避免把并发到达的新消息误标已读。 */
public record MessageReadRequest(@NotNull @Positive Long upToMessageId) {}
