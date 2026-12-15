package cn.lwccxy.campusloop.ai.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** AI 会话。仅映射现有表字段，会话 ID 同时作为 Agent 的 sessionId。 */
@Data
@TableName("ai_conversation")
public class AiConversation {
    @TableId(type = IdType.AUTO)
    private Long id;
    /** 认证用户的 ID，所有会话操作必须校验此字段。 */
    private Long userId;
    private String title;
    /** USER、ASSISTANT、TOOL 三类已持久化消息的总数。 */
    private Integer messageCount;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
