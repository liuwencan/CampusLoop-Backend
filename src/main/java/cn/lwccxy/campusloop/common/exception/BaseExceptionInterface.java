package cn.lwccxy.campusloop.common.exception;
/** BaseExceptionInterface：错误处理组件。 */
public interface BaseExceptionInterface {

	// 获取异常码
    String getErrorCode();

	// 获取异常信息
    String getErrorMessage();
}

