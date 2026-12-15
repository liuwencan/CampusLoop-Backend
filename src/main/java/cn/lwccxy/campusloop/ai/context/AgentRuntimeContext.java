package cn.lwccxy.campusloop.ai.context;

/**
 * 单轮 Agent 调用的不可变身份与追踪信息。
 * 由请求线程读取登录态后显式构造，通过 ToolExecutionContext 传递，禁止异步线程重取登录态。
 */
public class AgentRuntimeContext {

    // 用户ID
    private final String userId;
    // 会话ID
    private final String sessionId;
    // 链路追踪ID
    private final String traceId;


    public AgentRuntimeContext(String userId, String sessionId, String traceId){
        this.userId = userId;
        this.sessionId = sessionId;
        this.traceId = traceId;
    }

    // ================= 建造者模式 ==================
    public static Builder build(){
        return new Builder();
    }

    public String getUserId() {
        return userId;
    }

    public String getTraceId() {
        return traceId;
    }


    public String getSessionId() {
        return sessionId;
    }

    public static class Builder{

        private String userId;
        private String sessionId;
        private String traceId;

        public Builder userId(String userId){
            this.userId = userId;
            return this;
        }

        public Builder sessionId(String sessionId){
            this.sessionId = sessionId;
            return this;
        }

        public Builder traceId(String traceId){
            this.traceId = traceId;
            return this;
        }

        public AgentRuntimeContext builder(){
            return new AgentRuntimeContext(userId, sessionId, traceId);
        }
    }

}
