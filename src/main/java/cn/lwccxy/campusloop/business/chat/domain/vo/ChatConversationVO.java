package cn.lwccxy.campusloop.business.chat.domain.vo;

import java.time.LocalDateTime;

public record ChatConversationVO(Long id, ChatUserVO peer, long unreadCount,
        ChatMessageVO lastMessage, LocalDateTime lastMessageAt, LocalDateTime createdAt) {}
