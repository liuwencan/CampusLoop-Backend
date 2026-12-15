package cn.lwccxy.campusloop.ai.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ConversationRenameRequest(@NotBlank @Size(max = 200) String title) {}
