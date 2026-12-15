package cn.lwccxy.campusloop.system.common;

import cn.lwccxy.campusloop.common.exception.BizException;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import lombok.Data;

import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/** 管理端分页和日期范围；结束日期包含当天。 */
@Data
public class AdminQuery {
    private long pageNo = 1;
    private long pageSize = 20;
    private String keyword;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate startDate;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endDate;

    public void validateDates() {
        if (startDate != null && endDate != null && startDate.isAfter(endDate))
            throw new BizException("INVALID_ARGUMENT", "开始日期不能晚于结束日期");
        if ((startDate != null && (startDate.getYear() < 1000 || startDate.getYear() > 9999))
                || (endDate != null && (endDate.getYear() < 1000 || endDate.getYear() > 9999)))
            throw new BizException("INVALID_ARGUMENT", "日期超出数据库支持范围");
        if (LocalDate.of(9999, 12, 31).equals(endDate))
            throw new BizException("INVALID_ARGUMENT", "结束日期超出可查询范围");
    }

    public <T> Page<T> page() {
        validateDates();
        long size = Math.min(100, Math.max(1, pageSize));
        long number = Math.max(1, pageNo);
        if (number - 1 > Long.MAX_VALUE / size)
            throw new BizException("INVALID_ARGUMENT", "页码超出范围");
        return new Page<>(number, size);
    }

    public String keyword() {
        return keyword == null ? "" : keyword.trim();
    }
}
