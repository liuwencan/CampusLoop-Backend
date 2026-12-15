package cn.lwccxy.campusloop.business.chat.domain.vo;

import java.time.LocalDateTime;

/** readerId为本次读消息的用户，updatedCount为实际更新条数。 */
public record ChatReadVO(Long conversationId, Long readerId, Long upToMessageId,
                         LocalDateTime readAt, int updatedCount) {}
