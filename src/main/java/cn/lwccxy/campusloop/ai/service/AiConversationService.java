package cn.lwccxy.campusloop.ai.service;

import cn.lwccxy.campusloop.ai.domain.entity.AiConversation;
import cn.lwccxy.campusloop.ai.domain.entity.AiMessage;
import cn.lwccxy.campusloop.ai.domain.vo.AiMessagePage;
import cn.lwccxy.campusloop.ai.enums.MessageRole;
import cn.lwccxy.campusloop.ai.mapper.AiConversationMapper;
import cn.lwccxy.campusloop.ai.mapper.AiMessageMapper;
import cn.lwccxy.campusloop.business.identity.domain.entity.SysUser;
import cn.lwccxy.campusloop.business.identity.mapper.SysUserMapper;
import cn.lwccxy.campusloop.common.exception.BizException;
import cn.lwccxy.campusloop.common.response.PageResponse;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.MsgRole;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 独立 AI 会话的持久化边界。
 *
 * <p>所有读写同时校验认证用户和会话归属；消息中的 userId、createdBy 均由服务端赋值。
 * 用户消息和最终回复分别使用短事务保存，模型推理期间不持有数据库锁。</p>
 */
@Service
@RequiredArgsConstructor
public class AiConversationService {
    private static final String DEFAULT_TITLE = "新对话";

    private final AiConversationMapper conversations;
    private final AiMessageMapper messages;
    private final SysUserMapper users;
    private final ObjectMapper json;

    /**
     * 持久化问题
     * @param userId
     * @param conversationId
     * @param role
     * @param question
     * @return
     */
    @Transactional
    public AiMessage append(long userId, long conversationId, MessageRole role, String question) {
        // 与删除操作锁定同一会话，拒绝向已删除的会话追加迟到的模型回复。
        requireConversation(userId, conversationId, true);
        AiMessage message = new AiMessage();
        message.setConversationId(conversationId);
        message.setUserId(userId);
        message.setRole(role.name());
        message.setContent(question);
        message.setCreatedBy(userId);
        message.setCreateTime(java.time.LocalDateTime.now());
        messages.insert(message);
        return message;
    }

    /**
     * 为首次聊天解析会话：不存在时创建新记录，已存在时必须属于认证用户。
     * 新记录使用数据库生成的 ID；不能把客户端传入的未知 ID 直接作为主键保存。
     * 返回后事务已提交，调用方才可以启动异步标题任务。
     */
    @Transactional
    public ChatConversationResolution resolveForChat(long userId, long conversationId, String question) {
        requireActiveUser(userId);
        if (question == null || question.isBlank() || question.length() > 4000) {
            throw invalid("问题不能为空且最多4000字");
        }
        AiConversation existing = conversations.selectById(conversationId);
        if (existing != null) {
            if (!Objects.equals(existing.getUserId(), userId)) {
                throw new BizException("AI_CONVERSATION_NOT_FOUND", "AI会话不存在");
            }
            return new ChatConversationResolution(existing, false);
        }
        String normalized = question.strip();
        String title = normalized.substring(0, normalized.offsetByCodePoints(0,
                Math.min(8, normalized.codePointCount(0, normalized.length()))));
        return new ChatConversationResolution(create(userId, title), true);
    }

    /**
     * 仅当标题仍是本次默认值时更新，避免覆盖用户在模型生成期间手动修改的标题。
     * 会话已删除或已改名时更新零行即可，不重新创建，也不更新消息计数。
     */
    public void updateGeneratedTitle(long userId, long conversationId, String defaultTitle, String title) {
        if (title == null || title.isBlank() || title.length() > 200) return;
        conversations.update(null, new LambdaUpdateWrapper<AiConversation>()
                .eq(AiConversation::getId, conversationId).eq(AiConversation::getUserId, userId)
                .eq(AiConversation::getTitle, defaultTitle)
                .set(AiConversation::getTitle, title.strip()).set(AiConversation::getUpdateTime, LocalDateTime.now()));
    }

    public record ChatConversationResolution(AiConversation conversation, boolean created) {}

    /**
     * 新建属于当前用户的独立会话。每次调用均创建新记录，支持同一用户的多个主题。
     *
     * @param userId 从登录态获取的用户 ID
     * @param title 可选标题，未提供时在首次提问后自动命名
     * @return 已持久化的会话
     */
    @Transactional
    public AiConversation create(long userId, String title) {
        requireActiveUser(userId);
        if (title != null && title.length() > 200) throw invalid("标题最多200字");
        AiConversation row = new AiConversation();
        row.setUserId(userId);
        row.setTitle(title == null || title.isBlank() ? DEFAULT_TITLE : title.trim());
        row.setMessageCount(0);
        row.setCreateTime(LocalDateTime.now());
        row.setUpdateTime(row.getCreateTime());
        conversations.insert(row);
        return row;
    }

    /** 按更新时间分页列出本人会话，不查询普通聊天表或助手假用户。 */
    public PageResponse<AiConversation> list(long userId, int pageNo, int pageSize) {
        requireActiveUser(userId);
        int page = Math.max(1, pageNo);
        int size = Math.min(100, Math.max(1, pageSize));
        return PageResponse.success(conversations.listOwned(userId, size, PageResponse.getOffset(page, size)),
                page, conversations.countOwned(userId), size);
    }

    /** 校验归属并锁定会话，在同一事务中先删除全部关联消息，再删除会话。 */
    @Transactional
    public void delete(long userId, long conversationId) {
        requireConversation(userId, conversationId, true);
        messages.delete(new LambdaQueryWrapper<AiMessage>()
                .eq(AiMessage::getConversationId, conversationId));
        conversations.delete(new LambdaQueryWrapper<AiConversation>()
                .eq(AiConversation::getId, conversationId).eq(AiConversation::getUserId, userId));
    }

    /**
     * 校验会话归属；不存在和无权访问统一返回 404，避免泄露他人的会话是否存在。
     *
     * @param lock true 时必须从事务内调用，行锁用于消息写入、计数更新和会话删除
     */
    public AiConversation requireConversation(long userId, long conversationId, boolean lock) {
        requireActiveUser(userId);
        AiConversation row = lock ? conversations.lockOwned(userId, conversationId)
                : conversations.selectOne(new LambdaQueryWrapper<AiConversation>()
                        .eq(AiConversation::getId, conversationId).eq(AiConversation::getUserId, userId));
        if (row == null) throw new BizException("AI_CONVERSATION_NOT_FOUND", "AI会话不存在");
        return row;
    }


    /**
     * 读取本人会话的历史消息。游标必须属于同一会话；按时间和 ID 组合定位，避免同微秒消息漏读。
     */
    public AiMessagePage messages(long userId, long conversationId, Long beforeId, int size) {
        requireConversation(userId, conversationId, false);
        int limit = Math.min(100, Math.max(1, size));
        LambdaQueryWrapper<AiMessage> query = new LambdaQueryWrapper<AiMessage>()
                .eq(AiMessage::getConversationId, conversationId).eq(AiMessage::getUserId, userId);
        if (beforeId != null) {
            AiMessage boundary = requireMessage(userId, conversationId, beforeId);
            query.and(q -> q.lt(AiMessage::getCreateTime, boundary.getCreateTime())
                    .or(n -> n.eq(AiMessage::getCreateTime, boundary.getCreateTime()).lt(AiMessage::getId, beforeId)));
        }
        List<AiMessage> rows = new ArrayList<>(messages.selectList(query
                .orderByDesc(AiMessage::getCreateTime, AiMessage::getId).last("LIMIT " + (limit + 1))));
        boolean more = rows.size() > limit;
        if (more) rows.remove(rows.size() - 1);
        Long cursor = rows.isEmpty() ? null : rows.get(rows.size() - 1).getId();
        Collections.reverse(rows);
        return new AiMessagePage(rows, cursor, more);
    }


    /**
     * 在一个事务中保存本轮 TOOL 结果和最终 ASSISTANT 正文，并同步 message_count。
     *
     * <p>失败、中断或事务回滚均不会留下半轮工具结果。模型名称来自实际 Model 实例。
     * 最后一条消息仍需为本轮提问，否则拒绝迟到的回复，避免覆盖已继续的对话。</p>
     */
    @Transactional
    public AiMessage complete(long userId, long conversationId, long userMessageId, String answer,
                              String modelName, List<Map<String, Object>> artifacts) {
        requireConversation(userId, conversationId, true);
        AiMessage question = requireMessage(userId, conversationId, userMessageId);
        if (!"USER".equals(question.getRole())
                || !Objects.equals(messages.latestId(userId, conversationId), userMessageId)) {
            throw new BizException("CONVERSATION_STATE_INVALID", "本轮已被后续消息替代");
        }
        if (answer == null || answer.isBlank() || answer.length() > 100000
                || modelName == null || modelName.isBlank() || modelName.length() > 128) {
            throw new BizException("AGENT_FAILED", "助手未生成有效回复");
        }
        if (artifacts.size() > 100) throw new BizException("AGENT_FAILED", "工具结果超过单轮上限");
        int count = 0;
        for (Map<String, Object> artifact : artifacts) {
            Map<String, Object> content = new LinkedHashMap<>(artifact);
            content.put("userMessageId", userMessageId);
            insert(userId, conversationId, "TOOL", encode(content), null);
            count++;
        }
        AiMessage reply = insert(userId, conversationId, "ASSISTANT", answer, modelName);
        conversations.addMessages(userId, conversationId, count + 1, reply.getCreateTime());
        return reply;
    }

    /**
     * 从数据库恢复当前会话的有限文本上下文。
     * TOOL JSON 通过 recentArtifacts 作为参考数据传入，不能直接映射为缺少 tool_call 的模型 TOOL 消息。
     */
    public List<Msg> history(long userId, long conversationId, long userMessageId) {
        requireConversation(userId, conversationId, false);
        requireMessage(userId, conversationId, userMessageId);
        List<AiMessage> rows = messages.selectList(new LambdaQueryWrapper<AiMessage>()
                .eq(AiMessage::getConversationId, conversationId).eq(AiMessage::getUserId, userId)
                .le(AiMessage::getId, userMessageId).in(AiMessage::getRole, "USER", "ASSISTANT")
                .orderByDesc(AiMessage::getCreateTime, AiMessage::getId)
                .last("LIMIT " + 10));
        List<Msg> result = new ArrayList<>();
        int remaining = 4096;
        for (AiMessage message : rows) {
            if (message.getContent().length() > remaining) break;
            remaining -= message.getContent().length();
            boolean assistant = "ASSISTANT".equals(message.getRole());
            result.add(Msg.builder().role(assistant ? MsgRole.ASSISTANT : MsgRole.USER)
                    .name(assistant ? "assistant" : "user").textContent(message.getContent()).build());
        }
        Collections.reverse(result);
        return result;
    }

    /** 从持久化 TOOL 消息恢复最近结果的完整 JSON；整条纳入预算，避免截断 JSON。 */
    public String recentArtifacts(long userId, long conversationId, long userMessageId) {
        requireConversation(userId, conversationId, false);
        List<String> selected = new ArrayList<>();
        int remaining = 12000;
        for (AiMessage message : messages.recentTools(userId, conversationId, userMessageId, 8)) {
            if (message.getContent().length() > remaining) continue;
            selected.add(message.getContent());
            remaining -= message.getContent().length();
        }
        Collections.reverse(selected);
        return String.join("\n", selected);
    }

    private AiMessage requireMessage(long userId, long conversationId, long id) {
        AiMessage message = messages.selectOne(new LambdaQueryWrapper<AiMessage>()
                .eq(AiMessage::getId, id).eq(AiMessage::getConversationId, conversationId)
                .eq(AiMessage::getUserId, userId));
        if (message == null) throw new BizException("AI_MESSAGE_NOT_FOUND", "AI消息不存在");
        return message;
    }

    private AiMessage insert(long userId, long conversationId, String role, String content, String modelName) {
        AiMessage message = new AiMessage();
        message.setConversationId(conversationId);
        message.setUserId(userId);
        message.setRole(role);
        message.setContent(content);
        message.setCreatedBy(userId);
        message.setCreateTime(LocalDateTime.now());
        messages.insert(message);
        return message;
    }

    private String encode(Object value) {
        try { return json.writeValueAsString(value); }
        catch (JsonProcessingException ex) { throw new BizException("AGENT_FAILED", "工具结果无法保存"); }
    }

    private void requireActiveUser(long userId) {
        SysUser user = users.selectById(userId);
        if (user == null || !"ACTIVE".equals(user.getAccountStatus()) || "AI".equals(user.getRole())) {
            throw new BizException("AUTH_FORBIDDEN", "当前账号不可使用智能助手");
        }
    }

    private BizException invalid(String message) { return new BizException("INVALID_ARGUMENT", message); }
}
