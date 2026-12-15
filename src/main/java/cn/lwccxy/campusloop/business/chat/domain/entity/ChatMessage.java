package cn.lwccxy.campusloop.business.chat.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/** 一条持久化消息，readAt为空表示接收方未读。 */
@Data
@TableName("chat_message")
public class ChatMessage {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long conversationId;
    private Long senderId;
    private Long receiverId;
    private String clientMessageId;
    private String messageType;
    private String content;
    private String noticeType;
    private String extra;
    private Long itemId;
    private LocalDateTime readAt;
    private LocalDateTime createdAt;
}
