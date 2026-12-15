package cn.lwccxy.campusloop.business.chat.service;

import cn.lwccxy.campusloop.business.chat.domain.dto.*;
import cn.lwccxy.campusloop.business.chat.domain.vo.*;
import cn.lwccxy.campusloop.common.response.PageResponse;

/** userId只能来自HTTP登录上下文或已认证的WebSocket会话。 */
public interface ChatService {
    void requireActiveUser(long userId);
    ConversationOpenVO open(long userId, ConversationCreateRequest request);
    PageResponse<ChatConversationVO> conversations(long userId, int pageNo, int pageSize);
    ChatConversationVO conversation(long userId, long conversationId);
    MessageCursorVO messages(long userId, long conversationId, Long beforeId, Long afterId, int size);
    ChatMessageVO send(long userId, long conversationId, MessageSendRequest request);
    ChatReadVO read(long userId, long conversationId, MessageReadRequest request);
    UnreadCountVO unread(long userId);
}
