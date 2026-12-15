package cn.lwccxy.campusloop.common.sms;


import cn.hutool.core.util.RandomUtil;
import cn.lwccxy.campusloop.common.enums.ResponseCodeEnum;
import cn.lwccxy.campusloop.common.exception.BizException;
import cn.lwccxy.campusloop.common.response.Response;
import jakarta.annotation.Resource;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;
import java.util.List;

/**
 * 验证码服务
 */
@Service
public class VerificationCodeService{
    private static final long CODE_TTL_MINUTES = 1;
    private static final DefaultRedisScript<Long> VERIFY_AND_CONSUME = new DefaultRedisScript<>("""
            if redis.call('GET', KEYS[1]) == ARGV[1] then
                return redis.call('DEL', KEYS[1])
            end
            return 0
            """, Long.class);

    @Resource
    private RedisTemplate<String, Object> redisTemplate;
    @Resource
    private AliyunSmsHelper aliyunSmsHelper;


    /**
     * 根据手机号发送验证码
     * @param phone
     * @return
     */
    public Response<?> send(String phone) {

        // 构建验证码 redis key
        String key = "verification_code:" + phone;

        // 判断是否已发送验证码
        String limitKey = "verification_code:limit:" + phone;
        Boolean acquired = redisTemplate.opsForValue().setIfAbsent(limitKey, "1", CODE_TTL_MINUTES, TimeUnit.MINUTES);
        // 判断是否限流
        if (!Boolean.TRUE.equals(acquired)) {
            // 若之前发送的验证码未过期，则提示发送频繁
            throw new BizException(ResponseCodeEnum.VERIFICATION_CODE_SEND_FREQUENTLY);
        }

        // 生成 6 位随机数字验证码
        String verificationCode = RandomUtil.randomNumbers(6);

        // 调用第三方短信发送服务
        String signName = "速通互联验证码";
        String templateCode = "100001";
        String templateParam = String.format("{\"code\":\"%s\",\"min\":\"%s\"}", verificationCode, 5);
        if (!aliyunSmsHelper.sendMessage(signName, templateCode, phone, templateParam)) {
            redisTemplate.delete(limitKey);
            throw new BizException("DEPENDENCY_UNAVAILABLE", "短信发送失败");
        }

        redisTemplate.opsForValue().set(key, verificationCode, CODE_TTL_MINUTES, TimeUnit.MINUTES);

        return Response.success();
    }

    /** 校验 Redis 中的验证码，并在成功后一次性消费。 */
    public boolean verifyAndConsume(String phone, String code) {
        if (phone == null || code == null || !code.matches("\\d{6}")) {
            return false;
        }
        // ARGV 与发送时的 value 使用同一个序列化器，兼容现有 JSON 格式验证码。
        Long consumed = redisTemplate.execute(VERIFY_AND_CONSUME,
                List.of("verification_code:" + phone), code);
        return Long.valueOf(1).equals(consumed);
    }
}

