package cn.lwccxy.campusloop.system.report.domain.dto;

import cn.lwccxy.campusloop.system.common.AdminQuery;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class ReportQuery extends AdminQuery {
    private String status;
    private String targetType;
    private Long targetId;
    private Long reporterId;
}
