package cn.lwccxy.campusloop.ai.domain.vo;

import cn.lwccxy.campusloop.ai.domain.entity.AiMessage;
import java.util.List;

/** 消息按时间正序返回；下一页使用最早一条消息的 ID 查询更早记录。 */
public record AiMessagePage(List<AiMessage> items, Long nextCursor, boolean hasMore) {}
