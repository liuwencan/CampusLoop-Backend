package cn.lwccxy.campusloop.ai.agent;

import cn.lwccxy.campusloop.ai.context.AgentRuntimeContext;
import cn.lwccxy.campusloop.ai.context.AgentRuntimeContextHolder;
import cn.lwccxy.campusloop.ai.hook.AgentRegistryHook;
import cn.lwccxy.campusloop.ai.hook.ConfirmationHook;
import cn.lwccxy.campusloop.ai.hook.PersistSessionHook;
import cn.lwccxy.campusloop.ai.hook.ProgressNotificationHook;
import cn.lwccxy.campusloop.ai.sse.SseEmitterRegistry;
import cn.lwccxy.campusloop.ai.tool.AskUserTool;
import cn.lwccxy.campusloop.ai.tool.ItemSearchTools;
import io.agentscope.core.hook.PendingToolRecoveryHook;
import io.agentscope.core.memory.autocontext.AutoContextConfig;
import io.agentscope.core.memory.autocontext.AutoContextHook;
import io.agentscope.core.memory.autocontext.AutoContextMemory;
import io.agentscope.core.model.ExecutionConfig;
import io.agentscope.core.model.Model;
import io.agentscope.core.ReActAgent;
import io.agentscope.core.plan.PlanNotebook;
import io.agentscope.core.tool.ToolExecutionContext;
import io.agentscope.core.tool.Toolkit;
import io.agentscope.core.tool.mcp.McpClientWrapper;
import io.agentscope.core.tool.subagent.SubAgentConfig;
import io.agentscope.core.tool.subagent.SubAgentTool;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Scope;
import org.springframework.core.io.ClassPathResource;

import javax.sql.DataSource;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;


@Configuration("masterAgentConfiguration")
public class MasterAgent {

    private final Logger logger = LoggerFactory.getLogger(MasterAgent.class);
    private final String systemPrompt = loadSystemPrompt();

    private final SseEmitterRegistry sseEmitterRegistry;
    private final DataSource dataSource;
    private final Model model;
    private final ApplicationContext applicationContext;
    private final PersistSessionHook persistSessionHook;
    private final ConfirmationHook confirmationHook;
    private final ProgressNotificationHook progressNotificationHook;
    private final AgentRegistryHook agentRegistryHook;
    private final ItemSearchTools itemSearchTools;

    /**
     * 创建主智能体配置。
     */
    public MasterAgent(DataSource dataSource, Model model, ApplicationContext applicationContext,
                       SseEmitterRegistry sseEmitterRegistry, PersistSessionHook persistSessionHook, ConfirmationHook confirmationHook,
                       AgentRegistryHook agentRegistryHook, ProgressNotificationHook progressNotificationHook, ItemSearchTools itemSearchTools) {
        this.dataSource = dataSource;
        this.model = model;
        this.applicationContext = applicationContext;
        this.sseEmitterRegistry = sseEmitterRegistry;
        this.persistSessionHook = persistSessionHook;
        this.confirmationHook = confirmationHook;
        this.agentRegistryHook = agentRegistryHook;
        this.progressNotificationHook = progressNotificationHook;
        this.itemSearchTools = itemSearchTools;
    }


    /** 为每次对话创建隔离的主智能体及其差旅子智能体工具。 */
    @Bean
    @Scope("prototype")
    public ReActAgent masterAgent() {
        AgentRuntimeContext agentRuntimeContext = AgentRuntimeContextHolder.get();
        logger.info("[MasterAgent] 主智能体正在构建中, userId: {}, sessionId: {}", agentRuntimeContext.getUserId(), agentRuntimeContext.getSessionId());

        // 子智能体按工具调用所需任务独立响应，主智能体负责选择和组合它们的结果。
        Toolkit toolkit = new Toolkit();

        toolkit.registerTool(new AskUserTool());
        toolkit.registerTool(itemSearchTools);
        // 工具执行上下文, 后续可以在该Agent的多个Hook机制中去取出这些参数
        ToolExecutionContext context = ToolExecutionContext.builder()
                .register(agentRuntimeContext)
                .build();

        // AgentScope的六层上下文压缩机制
        AutoContextConfig autoContextConfig = AutoContextConfig.builder()
                .build();

        // 每次创建 prototype Agent 都绑定独立 Hook，避免并发会话共享运行时上下文。
        ReActAgent.Builder agentBuilder = ReActAgent.builder()
                .name("MasterAgent")
                .description("处理用户问题")
                .model(model)
                .sysPrompt(systemPrompt)
                .toolkit(toolkit)
                .toolExecutionContext(context)
                .maxIters(10)
                .toolExecutionConfig(ExecutionConfig.builder()
                        .timeout(Duration.ofMinutes(120)).build()) // 工具执行超时配置
                .hooks(List.of(agentRegistryHook, new AutoContextHook(), confirmationHook, persistSessionHook, new PendingToolRecoveryHook(), progressNotificationHook))
                .memory(new AutoContextMemory(autoContextConfig, model)); // AgentScope的六层上下文压缩机制

        ReActAgent masterAgent = agentBuilder.build();

        logger.info("MasterAgent 构建成功");
        return masterAgent;
    }

    /** 从 classpath 读取并缓存提示词，兼容开发环境和打包后的 JAR。 */
    private static String loadSystemPrompt() {
        try (InputStream input = new ClassPathResource("ai/master-agent-prompt.md").getInputStream()) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new IllegalStateException("无法加载主智能体提示词 ai/master-agent-prompt.md", exception);
        }
    }

}
