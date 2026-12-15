package cn.lwccxy.campusloop.common.enums;

import cn.lwccxy.campusloop.common.exception.BaseExceptionInterface;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum ResponseCodeEnum implements BaseExceptionInterface {

    // ----------- 通用异常状态码 -----------

    // ----------- 业务异常状态码 -----------
    VERIFICATION_CODE_SEND_FREQUENTLY("AUTH-20000", "请求太频繁，请 1 分钟后再试"),
    IDENTITY_FAILED("AUTH-20001", "身份核验失败, 请重新检查信息是否正确"),
    ;

    private final String errorCode;

    private final String errorMessage;
}