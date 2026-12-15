package cn.lwccxy.campusloop.ai.hook;

import cn.lwccxy.campusloop.ai.context.AgentRuntimeContext;
import cn.lwccxy.campusloop.ai.enums.SseEventEnum;
import cn.lwccxy.campusloop.ai.sse.SseEmitterRegistry;
import cn.lwccxy.campusloop.ai.sse.SseEmitterSender;
import io.agentscope.core.agent.Agent;
import io.agentscope.core.hook.Hook;
import io.agentscope.core.hook.HookEvent;
import io.agentscope.core.hook.PostActingEvent;
import io.agentscope.core.hook.PreActingEvent;
import io.agentscope.core.hook.ReasoningChunkEvent;
import io.agentscope.core.message.ContentBlock;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.TextBlock;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.message.ToolUseBlock;
import io.agentscope.core.plan.model.Plan;
import io.agentscope.core.plan.model.SubTask;
import io.agentscope.core.plan.model.SubTaskState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 将工具执行和智能体文本增量转换为统一 JSON 事件，推送给当前会话的时间线。
 */
public class ProgressNotificationHook implements Hook {

    private static final int HOOK_PRIORITY = 100;
    private static final Logger logger = LoggerFactory.getLogger(ProgressNotificationHook.class);

    // Hook 为共享实例，名称映射只读，避免不同会话并发调用时修改共享状态。
    private static final Map<String, String> TOOL_NAMES = Map.ofEntries(
            Map.entry("get_userinfo", "获取用户信息"));



    private final SseEmitterRegistry sseEmitterRegistry;

    /**
     * 创建时间线通知 Hook，复用会话已有的 SSE 连接。
     *
     * @param sseEmitterRegistry 会话 SSE 连接注册表
     */
    public ProgressNotificationHook(SseEmitterRegistry sseEmitterRegistry) {
        this.sseEmitterRegistry = sseEmitterRegistry;
    }

    /**
     * 返回默认优先级，使进度通知在凭证注入完成后处理工具调用。
     *
     * @return Progress Hook 优先级
     */
    @Override
    public int priority() {
        return HOOK_PRIORITY;
    }

    /**
     * 推送工具开始、工具结果和非空文本增量，始终返回原始事件以继续智能体执行。
     *
     * @param event AgentScope 事件
     * @param <T> 原始事件类型
     * @return 包含原始事件的响应流，JSON 数据通过 SSE 单独发送
     */
    @Override
    public <T extends HookEvent> Mono<T> onEvent(T event) {
        return Mono.deferContextual(contextView -> {
            // 仅使用本次订阅的上下文定位连接，不在共享 Hook 中保存用户或工具调用状态。
            AgentRuntimeContext runtimeContext = contextView.getOrDefault("agentRuntimeContext", null);
            if (runtimeContext == null) {
                return Mono.just(event);
            }
            SseEmitter emitter = sseEmitterRegistry.getEmitter(runtimeContext.getSessionId());
            if (emitter == null) {
                return Mono.just(event);
            }

            SseEventEnum eventType;
            if (event instanceof PreActingEvent actingEvent) {
                // ============ 工具调用前 ================
                if (actingEvent.getToolUse() == null) {
                    return Mono.just(event);
                }

                eventType = SseEventEnum.TOOL_START;
            } else if (event instanceof PostActingEvent actingEvent) {
                // ============ 工具调用后 ===============
                if (actingEvent.getToolUse() == null && actingEvent.getToolResult() == null) {
                    // AgentScope 可能产生缺少工具关联的结束事件，不能让进度 Hook 影响主链路。
                    return Mono.just(event);
                }

                ToolResultBlock result = actingEvent.getToolResult();
                if (result == null) {
                    return Mono.just(event);
                }
                eventType = SseEventEnum.TOOL_RESULT;
            } else if (event instanceof ReasoningChunkEvent reasoningEvent) {
                // ============ 推理块 ===============

                Msg chunk = reasoningEvent.getIncrementalChunk();
                String text = chunk == null ? null : chunk.getTextContent();
                // 保留有意义的空格增量，仅跳过无文本的工具调用片段，避免破坏文本拼接。
                if (text == null || text.isEmpty()) {
                    return Mono.just(event);
                }
            } else {
                return Mono.just(event);
            }
            return Mono.just(event);
        });
    }



    /**
     * 获取工具展示名称，兼容作为工具被调用的子智能体，未知名称保留原值。
     *
     * @param toolName 工具原始名称
     * @return 非空的展示描述
     */
    private String describeTool(String toolName) {
        if (toolName == null || toolName.isBlank()) {
            return "未知工具";
        }
        return TOOL_NAMES.getOrDefault(toolName, toolName);
    }

    /**
     * 按原始顺序提取结果文本，使用固定换行分隔，不将图片等非文本内容转成对象描述。
     *
     * @param output 工具结果内容块
     * @return 合并后的文本，无文本时返回空字符串
     */
    private String extractText(List<ContentBlock> output) {
        if (output == null) {
            return "";
        }
        // 固定提取规则保证相同文本内容和顺序得到相同字符串，不调用模型总结。
        return output.stream()
                .filter(TextBlock.class::isInstance)
                .map(TextBlock.class::cast)
                .map(TextBlock::getText)
                .filter(Objects::nonNull)
                .collect(Collectors.joining("\n"));
    }
}
