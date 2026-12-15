package cn.lwccxy.campusloop.system.common;

import cn.lwccxy.campusloop.common.exception.BizException;

import java.time.*;

public final class AdminSupport {
    private AdminSupport() {}

    public static LocalDateTime now() {
        return LocalDateTime.now(ZoneId.of("Asia/Shanghai"));
    }

    public static String reason(String reason) {
        if (reason == null || reason.isBlank() || reason.length() > 500)
            throw new BizException("INVALID_ARGUMENT", "操作原因不能为空且不能超过500字");
        return reason.trim();
    }

    public static <E extends Enum<E>> String enumFilter(Class<E> type, String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return Enum.valueOf(type, value.trim()).name();
        } catch (IllegalArgumentException ex) {
            throw new BizException("INVALID_ARGUMENT", "不支持的筛选值: " + value);
        }
    }

    public static BizException missing(String resource) {
        return new BizException("RESOURCE_NOT_FOUND", resource + "不存在");
    }

    public static BizException conflict(String message) {
        return new BizException("RESOURCE_CONFLICT", message);
    }
}
