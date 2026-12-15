package cn.lwccxy.campusloop.business.chat.service.impl;

import cn.lwccxy.campusloop.business.chat.domain.dto.*;
import cn.lwccxy.campusloop.business.chat.domain.entity.*;
import cn.lwccxy.campusloop.business.chat.domain.vo.*;
import cn.lwccxy.campusloop.business.chat.mapper.*;
import cn.lwccxy.campusloop.business.chat.service.ChatService;
import cn.lwccxy.campusloop.business.chat.websocket.*;
import cn.lwccxy.campusloop.business.identity.domain.entity.SysUser;
import cn.lwccxy.campusloop.business.identity.mapper.SysUserMapper;
import cn.lwccxy.campusloop.business.item.domain.entity.*;
import cn.lwccxy.campusloop.business.item.mapper.*;
import cn.lwccxy.campusloop.common.exception.BizException;
import cn.lwccxy.campusloop.common.response.PageResponse;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;

import java.net.URI;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 所有发送入口共享身份校验、幂等和事务边界。 */
@Service
@RequiredArgsConstructor
public class ChatServiceImpl implements ChatService {
    private final ChatConversationMapper conversations;
    private final ChatMessageMapper messages;
    private final SysUserMapper users;
    private final TradeItemMapper items;
    private final ItemImageMapper images;
    private final Validator validator;
    private final ApplicationEventPublisher events;

    @Override
    public void requireActiveUser(long userId) {
        requireActiveUser(users.selectById(userId));
    }

    private void requireActiveUser(SysUser user) {
        if (user == null || !"ACTIVE".equals(user.getAccountStatus()) || "AI".equals(user.getRole()) || "SYSTEM".equals(user.getRole())) {
            throw new BizException("AUTH_FORBIDDEN", "账号不可用");
        }
    }

    @Override
    @Transactional
    public ConversationOpenVO open(long userId, ConversationCreateRequest request) {
        validate(request);
        requireActiveUser(userId);
        TradeItem item = items.selectById(request.itemId());
        if (item == null || !"ON_SALE".equals(item.getStatus())) {
            throw new BizException("RESOURCE_NOT_FOUND", "商品不存在或已不可咨询");
        }
        long peerId = item.getSellerId();
        if (peerId == userId) throw invalid("不能与自己创建会话");
        requireActiveUser(peerId);
        long low = Math.min(userId, peerId), high = Math.max(userId, peerId);
        conversations.ensurePair(low, high);
        ChatConversation conversation = conversations.findPairForUpdate(low, high);
        return new ConversationOpenVO(toConversations(userId, List.of(conversation)).get(0),
                itemViews(List.of(item.getId())).get(item.getId()));
    }

    @Override
    public PageResponse<ChatConversationVO> conversations(long userId, int pageNo, int pageSize) {
        requireActiveUser(userId);
        int size = Math.min(100, Math.max(1, pageSize));
        int page = Math.max(1, pageNo);
        List<ChatConversation> rows = conversations.listMine(userId, size, ((long) page - 1) * size);
        return PageResponse.success(toConversations(userId, rows), page, conversations.countMine(userId), size);
    }

    @Override
    public ChatConversationVO conversation(long userId, long conversationId) {
        requireActiveUser(userId);
        return toConversations(userId, List.of(requireConversation(userId, conversationId, false))).get(0);
    }

    @Override
    public MessageCursorVO messages(long userId, long conversationId, Long beforeId, Long afterId, int size) {
        requireActiveUser(userId);
        requireConversation(userId, conversationId, false);
        if ((beforeId != null && beforeId <= 0) || (afterId != null && afterId <= 0)
                || (beforeId != null && afterId != null)) throw invalid("beforeId和afterId只能选一个正整数");
        int limit = Math.min(100, Math.max(1, size));
        LambdaQueryWrapper<ChatMessage> query = new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getConversationId, conversationId);
        if (afterId != null) {
            query.gt(ChatMessage::getId, afterId).orderByAsc(ChatMessage::getId);
        } else {
            query.lt(beforeId != null, ChatMessage::getId, beforeId).orderByDesc(ChatMessage::getId);
        }
        List<ChatMessage> rows = new ArrayList<>(messages.selectList(query.last("LIMIT " + (limit + 1))));
        boolean hasMore = rows.size() > limit;
        if (hasMore) rows.remove(rows.size() - 1);
        Long cursor = rows.isEmpty() ? null : rows.get(rows.size() - 1).getId();
        if (afterId == null) Collections.reverse(rows);
        return new MessageCursorVO(toMessages(rows), cursor, hasMore);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ChatMessageVO send(long userId, long conversationId, MessageSendRequest request) {
        validate(request);
        validatePayload(request);
        requireActiveUser(userId);
        // 同一会话串行分配消息ID并更新最后消息，防止提交乱序和最后消息倒退。
        ChatConversation conversation = requireConversation(userId, conversationId, true);
        SysUser recipient = users.selectById(peer(conversation, userId));
        if (recipient != null && "SYSTEM".equals(recipient.getRole())) {
            throw new BizException("AUTH_FORBIDDEN", "系统通知不支持回复");
        }
        ChatMessage duplicate = messages.findClient(conversationId, userId, request.clientMessageId());
        if (duplicate != null) {
            if (!Objects.equals(duplicate.getMessageType(), request.messageType())
                    || !Objects.equals(duplicate.getContent(), request.content())
                    || !Objects.equals(duplicate.getItemId(), request.itemId())) {
                throw new BizException("RESOURCE_CONFLICT", "同一clientMessageId不能用于不同内容");
            }
            return toMessages(List.of(duplicate)).get(0);
        }
        long receiverId = peer(conversation, userId);
        requireActiveUser(recipient);
        if ("ITEM".equals(request.messageType())) {
            TradeItem item = items.selectById(request.itemId());
            if (item == null || !"ON_SALE".equals(item.getStatus())) {
                throw new BizException("RESOURCE_NOT_FOUND", "商品不存在或已不可咨询");
            }
            if (item.getSellerId() != userId && item.getSellerId() != receiverId) {
                throw new BizException("AUTH_FORBIDDEN", "只能发送会话双方的商品");
            }
        }
        ChatMessage message = new ChatMessage();
        message.setConversationId(conversationId);
        message.setSenderId(userId);
        message.setReceiverId(receiverId);
        message.setClientMessageId(request.clientMessageId());
        message.setMessageType(request.messageType());
        message.setContent(request.content());
        message.setItemId(request.itemId());
        message.setCreatedAt(LocalDateTime.now());
        messages.insert(message);
        conversations.updateLast(conversationId, message.getId(), message.getCreatedAt());
        ChatMessageVO result = toMessages(List.of(message)).get(0);
        events.publishEvent(new ChatPushEvent(userId, receiverId, ChatFrame.of("MESSAGE", result)));
        return result;
    }

    @Override
    @Transactional
    public ChatReadVO read(long userId, long conversationId, MessageReadRequest request) {
        validate(request);
        requireActiveUser(userId);
        ChatConversation conversation = requireConversation(userId, conversationId, true);
        ChatMessage boundary = messages.lockInConversation(request.upToMessageId(), conversationId);
        if (boundary == null || boundary.getConversationId() != conversationId) {
            throw new BizException("CHAT_MESSAGE_NOT_FOUND", "已读边界消息不属于当前会话");
        }
        LocalDateTime now = LocalDateTime.now();
        int count = messages.markRead(conversationId, userId, request.upToMessageId(), now);
        ChatReadVO result = new ChatReadVO(conversationId, userId, request.upToMessageId(), now, count);
        if (count > 0) {
            events.publishEvent(new ChatPushEvent(userId, peer(conversation, userId), ChatFrame.of("READ", result)));
        }
        return result;
    }

    @Override
    public UnreadCountVO unread(long userId) {
        requireActiveUser(userId);
        return new UnreadCountVO(messages.selectCount(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getReceiverId, userId).isNull(ChatMessage::getReadAt)));
    }

    private ChatConversation requireConversation(long userId, long id, boolean lock) {
        ChatConversation row = lock ? conversations.lockById(id) : conversations.selectById(id);
        if (row == null || (row.getUserLowId() != userId && row.getUserHighId() != userId)) {
            throw new BizException("CHAT_CONVERSATION_NOT_FOUND", "会话不存在");
        }
        return row;
    }

    private long peer(ChatConversation row, long userId) {
        return row.getUserLowId() == userId ? row.getUserHighId() : row.getUserLowId();
    }

    private List<ChatConversationVO> toConversations(long userId, List<ChatConversation> rows) {
        if (rows.isEmpty()) return List.of();
        Map<Long, SysUser> peers = users.selectBatchIds(rows.stream().map(r -> peer(r, userId)).distinct().toList())
                .stream().collect(Collectors.toMap(SysUser::getId, Function.identity()));
        List<Long> lastIds = rows.stream().map(ChatConversation::getLastMessageId).filter(Objects::nonNull).toList();
        Map<Long, ChatMessageVO> last = lastIds.isEmpty() ? Map.of() :
                toMessages(messages.selectBatchIds(lastIds)).stream()
                        .collect(Collectors.toMap(ChatMessageVO::id, Function.identity()));
        Map<Long, Long> unread = messages.unreadByConversations(userId, rows.stream().map(ChatConversation::getId).toList())
                .stream().collect(Collectors.toMap(ChatMessageMapper.UnreadRow::getConversationId,
                        ChatMessageMapper.UnreadRow::getUnreadCount));
        return rows.stream().map(row -> {
            long peerId = peer(row, userId);
            SysUser user = peers.get(peerId);
            ChatUserVO userVO = new ChatUserVO(peerId, user == null ? "用户已注销" : user.getNickname(),
                    user == null ? null : user.getAvatarUrl(), user == null ? null : user.getRole());
            return new ChatConversationVO(row.getId(), userVO, unread.getOrDefault(row.getId(), 0L),
                    row.getLastMessageId() == null ? null : last.get(row.getLastMessageId()),
                    row.getLastMessageAt(), row.getCreatedAt());
        }).toList();
    }

    private List<ChatMessageVO> toMessages(List<ChatMessage> rows) {
        Map<Long, ChatItemVO> cards = itemViews(rows.stream().map(ChatMessage::getItemId)
                .filter(Objects::nonNull).distinct().toList());
        return rows.stream().map(m -> new ChatMessageVO(m.getId(), m.getConversationId(), m.getSenderId(),
                m.getReceiverId(), m.getClientMessageId(), m.getMessageType(), m.getContent(), m.getItemId(),
                m.getReadAt(), m.getCreatedAt(), m.getItemId() == null ? null : cards.get(m.getItemId()),
                m.getNoticeType(), m.getExtra() == null ? null : com.alibaba.fastjson2.JSON.parseObject(m.getExtra()))).toList();
    }

    private Map<Long, ChatItemVO> itemViews(List<Long> ids) {
        if (ids.isEmpty()) return Map.of();
        Map<Long, TradeItem> products = items.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(TradeItem::getId, Function.identity()));
        Map<Long, String> covers = new HashMap<>();
        images.selectList(new LambdaQueryWrapper<ItemImage>().in(ItemImage::getItemId, ids)
                .eq(ItemImage::getUploadVerified, 1).orderByAsc(ItemImage::getSortOrder, ItemImage::getId))
                .forEach(image -> covers.putIfAbsent(image.getItemId(), image.getUrl()));
        Map<Long, ChatItemVO> result = new HashMap<>();
        for (Long id : ids) {
            TradeItem item = products.get(id);
            boolean visible = item != null && Set.of("ON_SALE", "SOLD").contains(item.getStatus());
            result.put(id, visible ? new ChatItemVO(id, item.getTitle(), covers.get(id), item.getPrice(),
                    item.getStatus(), "ON_SALE".equals(item.getStatus()))
                    : new ChatItemVO(id, null, null, null, "UNAVAILABLE", false));
        }
        return result;
    }

    private void validate(Object request) {
        if (request == null || !validator.validate(request).isEmpty()) throw invalid("请求参数错误");
    }

    private void validatePayload(MessageSendRequest request) {
        switch (request.messageType()) {
            case "TEXT" -> {
                if (request.itemId() != null || request.content() == null || request.content().isBlank()) {
                    throw invalid("文本消息需要非空content，且不能包含itemId");
                }
            }
            case "IMAGE" -> {
                if (request.itemId() != null || !validImageUrl(request.content())) {
                    throw invalid("图片消息需要http或https图片URL，且不能包含itemId");
                }
            }
            case "ITEM" -> {
                if (request.itemId() == null || request.content() != null) {
                    throw invalid("商品卡片需要itemId，content应为空");
                }
            }
            default -> throw invalid("不支持的消息类型");
        }
    }

    private boolean validImageUrl(String value) {
        if (value == null || value.length() > 2048) return false;
        try {
            URI uri = URI.create(value);
            return ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))
                    && uri.getHost() != null && uri.getUserInfo() == null;
        } catch (IllegalArgumentException ignored) {
            return false;
        }
    }

    private BizException invalid(String message) {
        return new BizException("INVALID_ARGUMENT", message);
    }
}
