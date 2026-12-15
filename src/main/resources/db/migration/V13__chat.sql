-- MySQL 8.0.16+。所有关联均为逻辑外键，由chat服务校验。
CREATE TABLE chat_conversation (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '会话ID',
    user_low_id BIGINT NOT NULL COMMENT '双方较小用户ID，逻辑关联sys_user.id',
    user_high_id BIGINT NOT NULL COMMENT '双方较大用户ID，逻辑关联sys_user.id',
    last_message_id BIGINT DEFAULT NULL COMMENT '最后消息ID，逻辑关联chat_message.id',
    last_message_at DATETIME(6) DEFAULT NULL COMMENT '最后消息发送时间',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    UNIQUE KEY uk_chat_conversation_users (user_low_id, user_high_id),
    KEY idx_chat_conversation_low_recent (user_low_id, last_message_at, id),
    KEY idx_chat_conversation_high_recent (user_high_id, last_message_at, id),
    CONSTRAINT ck_chat_conversation_users CHECK (user_low_id < user_high_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户一对一会话';

CREATE TABLE chat_message (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '消息ID',
    conversation_id BIGINT NOT NULL COMMENT '逻辑关联chat_conversation.id',
    sender_id BIGINT NOT NULL COMMENT '发送者，逻辑关联sys_user.id',
    receiver_id BIGINT NOT NULL COMMENT '接收者，逻辑关联sys_user.id',
    client_message_id VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '客户端幂等标识，重试复用',
    message_type VARCHAR(20) NOT NULL DEFAULT 'TEXT' COMMENT 'TEXT文本/IMAGE图片/ITEM商品卡片',
    content TEXT DEFAULT NULL COMMENT '文本或图片URL，商品卡片为空',
    item_id BIGINT DEFAULT NULL COMMENT '商品卡片逻辑关联trade_item.id',
    read_at DATETIME(6) DEFAULT NULL COMMENT '接收方已读时间，NULL未读',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '服务端消息发送时间',
    UNIQUE KEY uk_chat_message_client (conversation_id, sender_id, client_message_id),
    KEY idx_chat_message_history (conversation_id, id),
    KEY idx_chat_message_receiver_unread (receiver_id, read_at, conversation_id),
    CONSTRAINT ck_chat_message_users CHECK (sender_id <> receiver_id),
    CONSTRAINT ck_chat_message_type CHECK (message_type IN ('TEXT', 'IMAGE', 'ITEM')),
    CONSTRAINT ck_chat_message_payload CHECK (
        (message_type IN ('TEXT', 'IMAGE') AND content IS NOT NULL
            AND CHAR_LENGTH(TRIM(content)) > 0 AND item_id IS NULL)
        OR (message_type = 'ITEM' AND item_id IS NOT NULL)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='会话消息';
