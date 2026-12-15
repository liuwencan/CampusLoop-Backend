package cn.lwccxy.campusloop.ai.domain.dto;

import jakarta.validation.constraints.Size;

/** 标题可省略，首个问题会生成默认标题。 */
public record ConversationCreateRequest(@Size(max = 200) String title) {}
