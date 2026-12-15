package cn.lwccxy.campusloop.business.chat.domain.vo;

import java.time.LocalDateTime;
import java.util.Map;

public record ChatMessageVO(Long id, Long conversationId, Long senderId, Long receiverId,
        String clientMessageId, String messageType, String content, Long itemId,
        LocalDateTime readAt, LocalDateTime createdAt, ChatItemVO item,
        String noticeType, Map<String, Object> extra) {}
