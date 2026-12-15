package cn.lwccxy.campusloop.common.security;

import cn.dev33.satoken.stp.StpUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.Duration;
import java.util.Locale;
/** ApiRateLimitInterceptor：安全组件。 */
@Component
public class ApiRateLimitInterceptor implements HandlerInterceptor {
    private final RateLimitService rateLimitService;
    private final long loginLimit;
    private final long verificationLimit;
    private final long writeLimit;

    public ApiRateLimitInterceptor(
            RateLimitService rateLimitService,
            @Value("${campusloop.rate-limit.login-per-minute:10}") long loginLimit,
            @Value("${campusloop.rate-limit.verification-per-hour:5}") long verificationLimit,
            @Value("${campusloop.rate-limit.write-per-minute:120}") long writeLimit) {
        this.rateLimitService = rateLimitService;
        this.loginLimit = loginLimit;
        this.verificationLimit = verificationLimit;
        this.writeLimit = writeLimit;
    }
    /** 根据接口路径和请求方法执行限流。 */

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String path = request.getRequestURI();
        String method = request.getMethod().toUpperCase(Locale.ROOT);
        String client = clientKey(request);

        if ("/api/business/auth/login".equals(path)) {
            rateLimitService.check("campusloop:limit:login:" + client, loginLimit, Duration.ofMinutes(1));
        }
        if (path.endsWith("/send-code")) {
            String account = request.getParameter("email");
            rateLimitService.check("campusloop:limit:verification:" +
                    (StringUtils.hasText(account) ? account.trim().toLowerCase(Locale.ROOT) : client),
                    verificationLimit, Duration.ofHours(1));
        }
        if (path.startsWith("/api/") && isWriteMethod(method)) {
            String subject = StpUtil.isLogin() ? "user:" + StpUtil.getLoginIdAsString() : "ip:" + client;
            rateLimitService.check("campusloop:limit:write:" + subject, writeLimit, Duration.ofMinutes(1));
        }
        return true;
    }

    private String clientKey(HttpServletRequest request) {
        // Forwarded headers are untrusted unless a trusted proxy explicitly normalizes them.
        return request.getRemoteAddr() == null ? "unknown" : request.getRemoteAddr();
    }

    private boolean isWriteMethod(String method) {
        return "POST".equals(method) || "PUT".equals(method)
                || "PATCH".equals(method) || "DELETE".equals(method);
    }
}
