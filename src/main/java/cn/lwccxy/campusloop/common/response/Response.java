package cn.lwccxy.campusloop.common.response;

import cn.lwccxy.campusloop.common.exception.BaseExceptionInterface;
import cn.lwccxy.campusloop.common.exception.BizException;
import lombok.Data;

import java.io.Serializable;
/** Response：统一响应对象。 */
@Data
public class Response<T> implements Serializable {

    // 是否成功，默认为 true
    /** 当前请求是否处理成功。 */
    private boolean success = true;
    // 响应消息
    /** 面向接口调用方的处理说明。 */
    private String message;
    // 异常码
    /** 供客户端识别的稳定错误码。 */
    private String errorCode;
    // 响应数据
    /** 成功响应所包含的业务数据。 */
    private T data;

    // =================================== 成功响应 ===================================
    public static <T> Response<T> success() {
        Response<T> response = new Response<>();
        return response;
    }

    public static <T> Response<T> success(T data) {
        Response<T> response = new Response<>();
        response.setData(data);
        return response;
    }

    // =================================== 失败响应 ===================================
    public static <T> Response<T> fail() {
        Response<T> response = new Response<>();
        response.setSuccess(false);
        return response;
    }

    public static <T> Response<T> fail(String errorMessage) {
        Response<T> response = new Response<>();
        response.setSuccess(false);
        response.setMessage(errorMessage);
        return response;
    }

    public static <T> Response<T> fail(String errorCode, String errorMessage) {
        Response<T> response = new Response<>();
        response.setSuccess(false);
        response.setErrorCode(errorCode);
        response.setMessage(errorMessage);
        return response;
    }

    public static <T> Response<T> fail(BizException bizException) {
        Response<T> response = new Response<>();
        response.setSuccess(false);
        response.setErrorCode(bizException.getErrorCode());
        response.setMessage(bizException.getErrorMessage());
        return response;
    }

    public static <T> Response<T> fail(BaseExceptionInterface baseExceptionInterface) {
        Response<T> response = new Response<>();
        response.setSuccess(false);
        response.setErrorCode(baseExceptionInterface.getErrorCode());
        response.setMessage(baseExceptionInterface.getErrorMessage());
        return response;
    }

}
