package cn.lwccxy.campusloop.system.admin.controller;

import cn.lwccxy.campusloop.common.response.PageResponse;
import cn.lwccxy.campusloop.system.admin.domain.vo.AdminAuditLogVO;
import cn.lwccxy.campusloop.system.admin.service.AuditLogService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
/** AuditLogController：HTTP 接口控制器。 */
@RequestMapping("/api/admin/audit-logs")
@RestController
public class AuditLogController {
    private final AuditLogService auditLogService;

    public AuditLogController(AuditLogService auditLogService) {
        this.auditLogService = auditLogService;
    }
    /** 按查询条件分页返回授权范围内的数据。 */

    @GetMapping
    public PageResponse<AdminAuditLogVO> page(
            @RequestParam(defaultValue = "1") long pageNo,
            @RequestParam(defaultValue = "20") long pageSize,
            @RequestParam(required = false) String targetType,
            @RequestParam(required = false) Long operatorId) {
        return auditLogService.page(pageNo, pageSize, targetType, operatorId);
    }
}
