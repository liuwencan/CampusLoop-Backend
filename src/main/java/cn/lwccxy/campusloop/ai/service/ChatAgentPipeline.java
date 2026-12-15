package cn.lwccxy.campusloop.ai.service;

import cn.lwccxy.campusloop.ai.agent.MasterAgent;
import cn.lwccxy.campusloop.ai.context.AgentRuntimeContext;
import cn.lwccxy.campusloop.ai.context.AgentRuntimeContextHolder;
import cn.lwccxy.campusloop.ai.domain.entity.AiMessage;
import cn.lwccxy.campusloop.ai.enums.MessageRole;
import cn.lwccxy.campusloop.ai.enums.SseEventEnum;
import cn.lwccxy.campusloop.ai.mapper.AiMessageMapper;
import cn.lwccxy.campusloop.ai.sse.SseEmitterRegistry;
import cn.lwccxy.campusloop.ai.sse.SseEmitterSender;
import cn.lwccxy.campusloop.common.utils.SpringContextUtil;
import io.agentscope.core.ReActAgent;
import io.agentscope.core.agent.*;
import io.agentscope.core.message.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.publisher.Flux;
import reactor.util.context.Context;

import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 一轮 Agent 执行的协调器：归属校验、任务互斥、模型事件、持久化与 SSE 生命周期。
 *
 * <p>会话和消息仅保存在 ai_conversation、ai_message。运行状态由 AiTaskRegistry 短期缓存；
 * 所有终态转换和回复提交在同一 Task 锁下执行，停止与完成只能有一个先成功。</p>
 */
@Slf4j
@Component
public class ChatAgentPipeline {
    static final long SSE_TIMEOUT_MS = java.time.Duration.ofMinutes(30).toMillis();
    private final AiConversationService conversations;
    private final AiMessageMapper messageMapper;
    private final ExecutorService chatTaskExecutor;
    private final SseEmitterRegistry emitterRegistry;
    private final AgentRegistry agentRegistry;

    public ChatAgentPipeline(AiConversationService conversations, AiMessageMapper messageMapper,
            @Qualifier("chatTaskExecutor") ExecutorService executor, SseEmitterRegistry emitterRegistry, AgentRegistry agentRegistry) {
        this.conversations = conversations;
        this.messageMapper = messageMapper;
        this.chatTaskExecutor = executor;
        this.emitterRegistry = emitterRegistry;
        this.agentRegistry = agentRegistry;
    }

    /**
     * 验证身份后登记任务，并在请求返回前保存用户提问；模型在后台运行。
     * @return 本轮独立的 SSE 响应，连接重建不会改变会话 ID
     */
    public SseEmitter execute(long userId, long requestedConversationId, String question) {
        // ====== 1. 会话校验，标题生成 ==============
        AiConversationService.ChatConversationResolution resolution =
                conversations.resolveForChat(userId, requestedConversationId, question);
        // 不存在时使用新持久化记录的真实 ID，后续任务、消息和 SSE 都归属同一个会话。
        long conversationId = resolution.conversation().getId();
        if (resolution.created()) {
            String defaultTitle = resolution.conversation().getTitle();
            // 事务已提交后才启动独立任务；模型超时、失败或线程池繁忙不影响默认标题与主对话。
            // TODO 异步更新标题
        }

        // 2. 问题持久化
        // 重试复用失败轮次的提问；新轮次插入 USER，createdBy 由认证用户确定。
        append(userId, conversationId, MessageRole.USER, question);

        // 3. 创建SSE连接 30分钟
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        emitterRegistry.register(String.valueOf(conversationId), emitter);

        // 构建运行时上下文并沿用会话已有的 AgentScope session。
        AgentRuntimeContext agentRuntimeContext = AgentRuntimeContext.build()
                .sessionId(String.valueOf(conversationId))
                .userId(String.valueOf(userId))
                .builder();

        try {
            chatTaskExecutor.execute(() -> {
                // 将Agent运行期间上下文放到ThreadLocal里面, 用于传递到Agent的构建中
                // 因为Agent是多例模式, 每次通过applicationContext.get()方法获取其实都是创建一个新的对象
                AgentRuntimeContextHolder.set(agentRuntimeContext);
                try {
                    ReActAgent agent;

                    // 用户发送的消息
                    List<Msg> inputMsgs = new ArrayList<>();
                    inputMsgs.add(Msg.builder().role(MsgRole.USER).textContent(question).build());

                    agent = SpringContextUtil.getBean("masterAgent", ReActAgent.class);
                    AtomicBoolean terminal = new AtomicBoolean();
                    // 将识别结果作为一次性系统消息传给主 Agent，原始用户消息仍单独保留，避免改写用户语义或污染历史。
                    Flux<Event> events = agent.stream(inputMsgs, StreamOptions.defaults());
                    events.doOnSubscribe(subscription ->
                                    agentRegistry.register(String.valueOf(conversationId), agent))
                            .doFinally(signal -> agentRegistry.unregister(String.valueOf(conversationId), agent))
                            .subscribe(event -> {
                                if (terminal.get()) {
                                    return;
                                }
                                if (event.getType() == EventType.REASONING) {
                                    // 推理事件
                                    String delta = event.getMessage().getTextContent();
                                    if (event.isLast()) {
                                        // 如果是最后一个事件不进行推送, 防止前端重复渲染
                                        return;
                                    }
                                    if (delta != null && !delta.isEmpty()) {
                                        SseEmitterSender.send(emitter, SseEventEnum.DELTA, delta);
                                    }
                                } else if (event.getType() == EventType.AGENT_RESULT) {
                                    Msg result = event.getMessage();
                                    GenerateReason reason = result == null ? null : result.getGenerateReason();
                                    // 某些模型不会发送中间推理事件，首次文本可能只出现在最终 Agent 结果中。
                                    if (result != null && result.getTextContent() != null
                                            && !result.getTextContent().isBlank()) {
                                    }

                                    if (isAskUserSuspension(result)) {
                                        // ask_user 暂停属于等待用户输入，Hook 已发送 ask 事件，此处正常结束当前 SSE。
                                        if (terminal.compareAndSet(false, true)) {
                                            emitter.complete();
                                        }
                                        return;
                                    }

                                    if (result == null || result.getRole() != MsgRole.ASSISTANT
                                            || (reason != null && reason != GenerateReason.MODEL_STOP
                                            && reason != GenerateReason.STRUCTURED_OUTPUT)) {
                                        if (terminal.compareAndSet(false, true)) {
//                                            sendError(emitter);
                                            emitter.complete();
                                        }
                                        return;
                                    }
                                    if (!terminal.compareAndSet(false, true)) {
                                        return;
                                    }

                                    // 最终消息覆盖可能包含中间轮次内容的增量缓存，作为持久化正文的权威结果。
                                    String resultText = result.getTextContent();

                                    log.info("本轮对话完毕, Agent最终输出的结果是： {}", resultText);
                                    // 仅在收到合法的最终 assistant 结果后落库并发送完成事件。
                                    append(userId, conversationId, MessageRole.ASSISTANT,
                                            resultText);
                                    emitter.complete();
                                }
                            }, throwable -> {
                                log.warn("[ChatAgentPipeline] Agent conversation {} failed",
                                        conversationId, throwable);
                                if (terminal.compareAndSet(false, true)) {
//                                    sendError(emitter);
                                    emitter.complete();
                                }
                            }, () -> { }, Context.of("agentRuntimeContext", agentRuntimeContext));
                } catch (Exception exception) {
                    log.warn("[ChatAgentPipeline] 后台执行会话失败, conversationId={}",
                            conversationId, exception);
//                    sendError(emitter);
                    emitter.complete();
                } finally {
                    // Agent 已经捕获上下文，及时清理请求线程中的 ThreadLocal，避免线程池复用导致上下文泄漏。
                    AgentRuntimeContextHolder.clear();
                }
            });
        } catch (RuntimeException exception) {
            log.warn("[ChatAgentPipeline] 无法提交会话后台任务, conversationId={}",
                    conversationId, exception);
//            sendError(emitter);
            emitter.complete();
        }

        return emitter;
    }

    /** 判断 AgentScope 结果是否是包含 ask_user 调用的正常暂停，而非真正的执行失败。 */
    private boolean isAskUserSuspension(Msg result) {
        if (result == null) {
            return false;
        }
        GenerateReason reason = result.getGenerateReason();
        boolean expectedStop = reason == GenerateReason.TOOL_SUSPENDED
                || reason == GenerateReason.REASONING_STOP_REQUESTED
                || reason == GenerateReason.ACTING_STOP_REQUESTED;
        boolean containsAskUser = result.getContentBlocks(ToolUseBlock.class).stream()
                .anyMatch(tool -> "ask_user".equals(tool.getName()));
        return expectedStop && containsAskUser;
    }

    /**
     * 持久化问题
     * @param userId
     * @param conversationId
     * @param role
     * @param question
     * @return
     */
    public AiMessage append(long userId, long conversationId, MessageRole role, String question) {
        return conversations.append(userId, conversationId, role, question);
    }



    /** 先校验归属再操作任务；停止与最终提交共享 Task 锁，重复停止不产生新消息。 */
    public void interrupt(long userId, long conversationId) {
        // 1. 校验会话归属, 防止越权中断其他用户的会话
        conversations.requireConversation(userId, conversationId, false);
        // 2. 从Map里面去获取agent实例, 调用提供的中断方法 interrupt() 执行中断
        // Registry 内部负责查询会话当前的 Agent 并发出中断请求。
        boolean interrupt = agentRegistry.interrupt(String.valueOf(conversationId));

        if (interrupt) {
            // 本机命中时由当前请求线程完成通知；跨节点命中则由 Redis 监听节点调用同一收尾逻辑。
            notifyInterrupted(String.valueOf(conversationId));
        }
    }

    /**
     * 向指定会话发送中断完成提示并结束对应 SSE 连接。
     *
     * @param sessionId 会话标识
     */
    public void notifyInterrupted(String sessionId) {
        SseEmitter emitter = emitterRegistry.getEmitter(sessionId);
        // 中断后通过增量事件提示用户，并在发送后结束当前 SSE 连接。
        SseEmitterSender.send(emitter, SseEventEnum.DELTA,
                "已经成功中断Agent执行, 还有什么可以帮助到您的吗？");
        if (emitter != null) {
            emitter.complete();
        }
    }


    /**
     * 恢复执行，并先记录用户对澄清问题的回复。
     *
     * @param userId 当前用户标识
     * @param conversationId 要恢复的会话标识
     * @param toolCallId 等待恢复的工具调用标识
     * @param resumeAnswer 用户对澄清问题的回复
     * @return 恢复后的流式响应
     */
    public SseEmitter resume(Long userId, Long conversationId, String toolCallId, String resumeAnswer) {
        log.info("resume方法执行, sessionId: {}", conversationId);

        // 先持久化用户回复，确保会话历史在恢复 Agent 执行前已经完整记录。
        append(userId, conversationId, MessageRole.USER, resumeAnswer);

        // ========= 用户回答作为工具的执行结果 ==========
        ToolResultBlock resumeToolMsg = ToolResultBlock.builder()
                .id(toolCallId)
                .name("ask_user")
                .output(List.of(TextBlock.builder().text(resumeAnswer).build()))
                .build();

        Msg toolResultMsg = Msg.builder()
                .role(MsgRole.TOOL)
                .name("user")
                .content(resumeToolMsg)
                .build();

        String traceId = UUID.randomUUID().toString();
        // 构建运行时上下文并沿用会话已有的 AgentScope session，同时关联本次恢复请求的 traceId。
        AgentRuntimeContext agentRuntimeContext = AgentRuntimeContext.build()
                .sessionId(conversationId.toString())
                .userId(userId.toString())
                .traceId(traceId)
                .builder();
        // Agent 构建阶段通过线程本地上下文捕获当前恢复请求的身份与追踪信息。
        AgentRuntimeContextHolder.set(agentRuntimeContext);
        ReActAgent masterAgent;
        try {
            masterAgent = SpringContextUtil.getBean("masterAgent", ReActAgent.class);
        } finally {
            AgentRuntimeContextHolder.clear();
        }

        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        emitterRegistry.register(conversationId.toString(), emitter);

        Flux<Event> events = masterAgent.stream(List.of(toolResultMsg));
        AtomicBoolean terminal = new AtomicBoolean();
        events.doOnSubscribe(subscription -> agentRegistry.register(conversationId.toString(), masterAgent))
                .doFinally(signal -> agentRegistry.unregister(conversationId.toString(), masterAgent))
                .subscribe(event -> {
                    if (terminal.get()) {
                        return;
                    }
                    if (event.getType() == EventType.REASONING) {
                        // 最后一个推理事件可能携带完整回复，跳过它以免在增量文本后重复推送。
                        if (event.isLast()) {
                            return;
                        }
                        String delta = event.getMessage().getTextContent();
                        if (delta != null && !delta.isEmpty()) {
                            SseEmitterSender.send(emitter, SseEventEnum.DELTA, delta);
                        }
                    } else if (event.getType() == EventType.AGENT_RESULT) {
                        Msg result = event.getMessage();
                        GenerateReason reason = result == null ? null : result.getGenerateReason();

                        if (isAskUserSuspension(result)) {
                            if (terminal.compareAndSet(false, true)) {
                                emitter.complete();
                            }
                            return;
                        }

                        if (result == null || result.getRole() != MsgRole.ASSISTANT
                                || (reason != null && reason != GenerateReason.MODEL_STOP
                                && reason != GenerateReason.STRUCTURED_OUTPUT)) {
                            if (terminal.compareAndSet(false, true)) {
                                emitter.complete();
                            }
                            return;
                        }

                        if (!terminal.compareAndSet(false, true)) {
                            return;
                        }
                        // Agent 最终结果（包括 AgentScope 生成的中断回复）是持久化正文的权威内容。
                        String resultText = result.getTextContent();
                        log.info("本轮对话完毕, Agent最终输出的结果是： {}", resultText);
                        append(userId, conversationId, MessageRole.ASSISTANT, resultText);
                        emitter.complete();
                    }
                }, throwable -> {
                    log.warn("[ChatAgentPipeline] Agent conversation {} failed", conversationId, throwable);
                    if (terminal.compareAndSet(false, true)) {
                        emitter.complete();
                    }
                }, () -> { }, Context.of("agentRuntimeContext", agentRuntimeContext));

        return emitter;
    }

}
