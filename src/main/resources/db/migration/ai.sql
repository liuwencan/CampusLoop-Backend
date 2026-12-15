CREATE TABLE `ai_message` (
                             `id` bigint NOT NULL AUTO_INCREMENT COMMENT '消息ID',
                             `conversation_id` bigint NOT NULL COMMENT '所属会话',
                             `user_id` bigint NOT NULL COMMENT '归属用户，与会话一致',
                             `role` varchar(16) NOT NULL COMMENT 'USER/ASSISTANT/TOOL',
                             `content` longtext NOT NULL COMMENT '消息正文',
                             `model_name` varchar(128) DEFAULT NULL COMMENT '模型名称',
                             `created_by` bigint NOT NULL COMMENT '发起操作的认证用户',
                             `create_time` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '创建时间',
                             PRIMARY KEY (`id`),
                             KEY `idx_message_conversation_time` (`conversation_id`,`create_time`,`id`)
) ENGINE=InnoDB AUTO_INCREMENT=973 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci ROW_FORMAT=DYNAMIC COMMENT='Agent会话消息';

CREATE TABLE `ai_conversation` (
                                  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '会话ID',
                                  `user_id` bigint NOT NULL COMMENT '归属用户',
                                  `title` varchar(200) NOT NULL COMMENT '会话标题',
                                  `message_count` int NOT NULL DEFAULT '0' COMMENT '已持久化消息数',
                                  `create_time` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '创建时间',
                                  `update_time` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '更新时间',
                                  PRIMARY KEY (`id`),
                                  UNIQUE KEY `uk_conversation_runtime_session` (`runtime_session_id`),
                                  KEY `idx_conversation_user_time` (`user_id`,`update_time`,`id`),
                                  KEY `idx_conversation_user_status_time` (`user_id`,`status`,`update_time`,`id`)
) ENGINE=InnoDB AUTO_INCREMENT=357 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci ROW_FORMAT=DYNAMIC COMMENT='用户Agent会话';