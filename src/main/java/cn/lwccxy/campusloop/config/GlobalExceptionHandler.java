package cn.lwccxy.campusloop.config;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.exception.NotRoleException;
import cn.dev33.satoken.exception.SaTokenException;
import cn.lwccxy.campusloop.common.exception.BizException;
import cn.lwccxy.campusloop.common.exception.CommonErrorCode;
import cn.lwccxy.campusloop.common.response.Response;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/** 统一返回 JSON 错误，避免泄漏认证凭据、SQL 或内部堆栈。 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BizException.class)
    public ResponseEntity<Response<Void>> business(BizException ex) {
        int status = switch (ex.getErrorCode()) {
            case "AUTH_NOT_LOGIN", "AUTH_INVALID_CREDENTIALS" -> 401;
            case "AUTH_FORBIDDEN", "PASSWORD_CHANGE_REQUIRED", "AUTH_VERIFICATION_REQUIRED" -> 403;
            case "RATE_LIMITED", "AUTH-20000" -> 429;
            case "USER_ALREADY_EXISTS", "PROFILE_ALREADY_EXISTS", "CONVERSATION_BUSY",
                 "CONVERSATION_STATE_INVALID", "RESOURCE_CONFLICT", "ACL_RULE_EXISTS",
                 "CATEGORY_NAME_CONFLICT", "CATEGORY_IN_USE", "IDENTITY_DUPLICATE",
                 "IDENTITY_ALREADY_VERIFIED", "ITEM_AUDIT_IN_PROGRESS", "ITEM_STATE_CONFLICT",
                 "ORDER_PAYMENT_EXPIRED", "ORDER_SELF_PURCHASE", "PAYMENT_RESULT_PENDING" -> 409;
            case "IMAGE_COUNT_INVALID", "IMAGE_SIZE_INVALID", "IMAGE_FORMAT_INVALID" -> 400;
            case "IMAGE_STORAGE_UNAVAILABLE", "ALIPAY_NOT_CONFIGURED" -> 503;
            case "ALIPAY_PAGE_FAILED" -> 502;
            case "USER_NOT_FOUND", "ROLE_NOT_FOUND", "DEPARTMENT_NOT_FOUND", "RESOURCE_NOT_FOUND",
                 "CHAT_CONVERSATION_NOT_FOUND", "CHAT_MESSAGE_NOT_FOUND", "AI_CONVERSATION_NOT_FOUND",
                 "AI_MESSAGE_NOT_FOUND", "DOCUMENT_NOT_FOUND",
                 "DOCUMENT_ACL_NOT_FOUND", "ACL_PRINCIPAL_NOT_FOUND" -> 404;
            case "CHAT_STREAM_FAILED", "AGENT_FAILED" -> 502;
            case "AUTH_REDIS_UNAVAILABLE", "DEPENDENCY_UNAVAILABLE" -> 503;
            default -> 400;
        };
        return json(status, Response.fail(ex));
    }
    /** 将未登录异常转换为 HTTP 401 响应。 */

    @ExceptionHandler({NotLoginException.class})
    public ResponseEntity<Response<Void>> notLogin(Exception ex) {
        return json(401, Response.fail(CommonErrorCode.AUTH_NOT_LOGIN));
    }
    /** 将权限不足异常转换为 HTTP 403 响应。 */

    @ExceptionHandler({NotPermissionException.class, NotRoleException.class})
    public ResponseEntity<Response<Void>> forbidden(Exception ex) {
        return json(403, Response.fail(CommonErrorCode.AUTH_FORBIDDEN));
    }
    /** 记录令牌异常类型并返回认证错误。 */

    @ExceptionHandler({SaTokenException.class})
    public ResponseEntity<Response<Void>> tokenFailure(Exception ex) {
        log.warn("Sa-Token authentication failed: {}", ex.getClass().getSimpleName());
        return json(401, Response.fail(CommonErrorCode.AUTH_NOT_LOGIN));
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, ConstraintViolationException.class,
            HandlerMethodValidationException.class, HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class})
    /** 将参数校验异常映射为参数错误。 */
    public ResponseEntity<Response<Void>> invalidRequest(Exception ex) {
        return json(400, Response.fail(CommonErrorCode.INVALID_ARGUMENT));
    }
    /** 将数据库完整性冲突映射为资源冲突。 */

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Response<Void>> integrityConflict(DataIntegrityViolationException ex) {
        log.warn("Data integrity constraint rejected request: {}", ex.getClass().getSimpleName());
        return json(409, Response.fail(CommonErrorCode.RESOURCE_CONFLICT));
    }
    /** 将 Redis 连接失败映射为依赖不可用。 */

    @ExceptionHandler(RedisConnectionFailureException.class)
    public ResponseEntity<Response<Void>> redisUnavailable(RedisConnectionFailureException ex) {
        log.error("Redis is unavailable", ex);
        return json(503, Response.fail(CommonErrorCode.DEPENDENCY_UNAVAILABLE));
    }
    /** 该方法执行当前组件声明的业务职责。 */

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<Response<Void>> methodNotSupported(Exception ex) {
        return json(405, Response.fail("METHOD_NOT_ALLOWED", "请求方法不支持"));
    }
    /** 该方法执行当前组件声明的业务职责。 */

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<Response<Void>> routeNotFound(NoResourceFoundException ex) {
        return json(404, Response.fail(CommonErrorCode.RESOURCE_NOT_FOUND));
    }
    /** 该方法执行当前组件声明的业务职责。 */

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Response<Void>> unexpected(Exception ex) {
        log.error("Unhandled service exception", ex);
        return json(500, Response.fail(CommonErrorCode.INTERNAL_ERROR));
    }

    private ResponseEntity<Response<Void>> json(int status, Response<Void> body) {
        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body);
    }
}
