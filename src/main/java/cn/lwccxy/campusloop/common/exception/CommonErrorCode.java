package cn.lwccxy.campusloop.common.exception;
/** 跨业务域稳定错误码；业务模块可在其领域内定义更具体的错误码。 */

public enum CommonErrorCode implements BaseExceptionInterface {
    /** AUTH_NOT_LOGIN 表示请求缺少有效登录会话。 */
    AUTH_NOT_LOGIN("AUTH_NOT_LOGIN", "请先登录"),
    /** AUTH_FORBIDDEN 表示当前用户没有执行该操作的权限。 */
    AUTH_FORBIDDEN("AUTH_FORBIDDEN", "无权执行此操作"),
    /** AUTH_INVALID_CREDENTIALS 表示账号或密码校验失败。 */
    AUTH_INVALID_CREDENTIALS("AUTH_INVALID_CREDENTIALS", "账号或密码错误"),
    /** AUTH_VERIFICATION_REQUIRED 表示交易前置认证尚未完成。 */
    AUTH_VERIFICATION_REQUIRED("AUTH_VERIFICATION_REQUIRED", "请先完成身份认证"),
    /** RESOURCE_NOT_FOUND 表示资源不存在或当前用户无权感知其存在。 */
    RESOURCE_NOT_FOUND("RESOURCE_NOT_FOUND", "资源不存在"),
    /** RESOURCE_CONFLICT 表示资源当前状态不允许该操作。 */
    RESOURCE_CONFLICT("RESOURCE_CONFLICT", "资源状态冲突"),
    /** INVALID_ARGUMENT 表示请求参数未通过校验。 */
    INVALID_ARGUMENT("INVALID_ARGUMENT", "请求参数错误"),
    /** DEPENDENCY_UNAVAILABLE 表示外部依赖服务暂时不可用。 */
    DEPENDENCY_UNAVAILABLE("DEPENDENCY_UNAVAILABLE", "依赖服务暂不可用"),
    /** INTERNAL_ERROR 表示服务端未预期的内部错误。 */
    INTERNAL_ERROR("INTERNAL_ERROR", "服务暂不可用");

    private final String errorCode;
    private final String errorMessage;

    CommonErrorCode(String errorCode, String errorMessage) {
        this.errorCode = errorCode;
        this.errorMessage = errorMessage;
    }
    /** 返回稳定错误码。 */

    @Override
    public String getErrorCode() {
        return errorCode;
    }
    /** 返回错误说明。 */

    @Override
    public String getErrorMessage() {
        return errorMessage;
    }
}
