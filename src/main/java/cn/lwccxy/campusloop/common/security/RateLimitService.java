package cn.lwccxy.campusloop.common.security;

import cn.lwccxy.campusloop.common.exception.BizException;
import cn.lwccxy.campusloop.common.exception.CommonErrorCode;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
/** RateLimitService：安全组件。 */
@Component
public class RateLimitService {
    private static final DefaultRedisScript<Long> INCREMENT_WITH_TTL = new DefaultRedisScript<>(
            "local count = redis.call('INCR', KEYS[1]); " +
                    "if count == 1 then redis.call('EXPIRE', KEYS[1], ARGV[1]); end; " +
                    "return count",
            Long.class);

    private final StringRedisTemplate redisTemplate;

    public RateLimitService(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /** 使用 Redis 计数器校验指定时间窗口内的请求次数。
     * @param key 限流计数键
     * @param limit 时间窗口允许的最大次数
     * @param window 计数窗口长度
     * @throws BizException 超限或 Redis 服务不可用时抛出
     */
    public void check(String key, long limit, Duration window) {
        long ttlSeconds = Math.max(1L, window.toSeconds());
        Long count = redisTemplate.execute(INCREMENT_WITH_TTL, List.of(key), Long.toString(ttlSeconds));
        if (count == null) {
            throw new BizException(CommonErrorCode.DEPENDENCY_UNAVAILABLE);
        }
        if (count > limit) {
            throw new BizException("RATE_LIMITED", "请求过于频繁，请稍后再试");
        }
    }
}
