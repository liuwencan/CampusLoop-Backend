package cn.lwccxy.campusloop.system.report.domain.vo;

import cn.lwccxy.campusloop.system.report.domain.entity.UserReport;

import java.time.LocalDateTime;

public record ReportVO(
        Long id,
        Long reporterId,
        String targetType,
        Long targetId,
        String reason,
        String status,
        String handleReason,
        LocalDateTime handledAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
    public static ReportVO from(UserReport r) {
        return new ReportVO(
                r.getId(),
                r.getReporterId(),
                r.getTargetType(),
                r.getTargetId(),
                r.getReason(),
                r.getStatus(),
                r.getHandleReason(),
                r.getHandledAt(),
                r.getCreatedAt(),
                r.getUpdatedAt());
    }
}
