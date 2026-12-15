package cn.lwccxy.campusloop.ai.hook;

import cn.lwccxy.campusloop.ai.context.AgentRuntimeContext;
import cn.lwccxy.campusloop.ai.context.CorpTripSessionKey;
import io.agentscope.core.ReActAgent;
import io.agentscope.core.hook.*;
import io.agentscope.core.session.Session;
import io.agentscope.core.state.SessionKey;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

/**
 * 持久化Session Hook, 用于支持Agent的多轮对话
 */
public class PersistSessionHook implements Hook {

    private final Logger logger = LoggerFactory.getLogger(PersistSessionHook.class);
    private final Session session;

    public PersistSessionHook(Session session) {
        this.session = session;
    }

    @Override
    public <T extends HookEvent> Mono<T> onEvent(T event) {
        return Mono.deferContextual(contextView -> {

            if(event instanceof ReasoningChunkEvent){
                // 推理Chunk事件直接短路
                return Mono.just(event);
            }

            // 优先从 Reactor Context 获取，未传入时使用 Agent 创建时保存的上下文
            AgentRuntimeContext runtimeContext =
                    contextView.getOrDefault("agentRuntimeContext", null);

            String sessionId = null;
            if (runtimeContext != null) {
                sessionId = runtimeContext.getSessionId();
            }else{
                // 获取不到sessionId直接短路
                return Mono.just(event);
            }

            ReActAgent agent = (ReActAgent) event.getAgent();
            String agentName = agent.getName();
            String agentId = agent.getAgentId();
            SessionKey sessionKey = new CorpTripSessionKey(sessionId, agentName);

            if(event instanceof PreCallEvent){
                // 智能体处理前
                // 每次智能体开始处理前都需要去数据库加载上一轮的历史记忆
                boolean isLoad = agent.loadIfExists(session, sessionKey);
                logger.info("历史记忆加载成功, sessionId={}", sessionId);
            }else{
                agent.saveTo(session, sessionKey);
            }

            return Mono.just(event);
        });
    }

    @Override
    public int priority() {
        // 比 PendingToolRecoveryHook、AutoMemoryHook 的优先级要高, 因为 PendingToolRecoveryHook 需要拿到历史会话记忆去做处理兜底, 否则看不到记忆。
        // AutoMemoryHook 上下文压缩也需要看到上下文的消息判断需不需要压缩
        return -1;
    }
}
