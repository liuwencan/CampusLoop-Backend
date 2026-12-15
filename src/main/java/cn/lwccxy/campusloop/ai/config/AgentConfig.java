package cn.lwccxy.campusloop.ai.config;

import cn.lwccxy.campusloop.ai.hook.ConfirmationHook;
import cn.lwccxy.campusloop.ai.hook.PersistSessionHook;
import cn.lwccxy.campusloop.ai.hook.ProgressNotificationHook;
import cn.lwccxy.campusloop.ai.service.AiConversationService;
import cn.lwccxy.campusloop.ai.service.ChatAgentPipeline;
import cn.lwccxy.campusloop.ai.sse.SseEmitterRegistry;
import io.agentscope.core.session.Session;
import io.agentscope.core.session.mysql.MysqlSession;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import javax.sql.DataSource;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Configuration
public class AgentConfig {

    /**
     * 为聊天流式请求提供虚拟线程执行器，避免意图识别和 Agent 推理占用请求线程。
     *
     * @return 聊天后台任务执行器
     */
    @Bean(name = "chatTaskExecutor", destroyMethod = "close")
    public ExecutorService chatTaskExecutor() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }


    /**
     * AgentScope MySQL 会话存储。
     * 复用项目已有的 DataSource（Druid），自动建表。
     * 表名默认为 {@code agentscope_session}，用于持久化 Agent 多轮对话历史。
     */
    @Bean
    public Session mysqlSession(DataSource dataSource) {
        return new MysqlSession(dataSource, "campusloop", "agentscope_session", true);
    }



    @Bean
    public PersistSessionHook persistSessionHook(Session mysqlSession) {
        return new PersistSessionHook(mysqlSession);
    }

    /**
     * 创建用于推送 ask_user 确认请求并持久化工具调用记录的 Hook。
     *
     * @param sseEmitterRegistry SSE 连接注册表
     * @param aiConversationService
     * @return 确认 Hook 实例
     */
    @Bean
    public ConfirmationHook confirmationHook(SseEmitterRegistry sseEmitterRegistry,
                                             AiConversationService aiConversationService) {
        return new ConfirmationHook(sseEmitterRegistry, aiConversationService);
    }

    /**
     * 进度通知Hook
     * @param sseEmitterRegistry
     * @return
     */
    @Bean
    public ProgressNotificationHook progressNotificationHook(SseEmitterRegistry sseEmitterRegistry) {
        return new ProgressNotificationHook(sseEmitterRegistry);
    }
}
