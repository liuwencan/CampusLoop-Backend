package cn.lwccxy.campusloop.ai.sse;

import cn.lwccxy.campusloop.ai.enums.SseEventEnum;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;

/** 负责向指定 SSE 连接发送流式事件。 */
public class SseEmitterSender {
    private static final Logger logger = LoggerFactory.getLogger(SseEmitterSender.class);

    /** 向指定 SSE 连接发送命名事件；写入失败时关闭连接触发清理。 */
    public static void send(SseEmitter emitter, SseEventEnum event, Object data) {
        // 会话连接尚未注册或已被移除时，不尝试写入 SSE 响应。
        if (emitter == null) {
            return;
        }

        try {
            // 发送器仅封装 SSE 事件写入，连接的注册和生命周期由其他组件管理。
            emitter.send(SseEmitter.event().name(event.getCode()).data(data));
        } catch (IOException | IllegalStateException ex) {
            logger.debug("SSE 连接已关闭，event={}", event);
            // 结束连接，使流水线的生命周期回调取消订阅并释放执行状态。
            try { emitter.completeWithError(ex); }
            catch (IllegalStateException ignored) { /* 已结束的连接无需重复关闭。 */ }
        }
    }
}
