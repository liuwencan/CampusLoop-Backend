package cn.lwccxy.campusloop.business.chat.domain.vo;

import java.util.List;

/** items始终按消息ID升序；nextCursor用于当前方向继续分页。 */
public record MessageCursorVO(List<ChatMessageVO> items, Long nextCursor, boolean hasMore) {}
