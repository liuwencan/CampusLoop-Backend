package cn.lwccxy.campusloop.system.admin.service.impl;

import cn.lwccxy.campusloop.system.admin.domain.entity.AdminAuditLog;
import cn.lwccxy.campusloop.system.admin.mapper.AdminAuditLogMapper;
import cn.lwccxy.campusloop.system.admin.service.AuditLogService;
import cn.lwccxy.campusloop.common.response.PageResponse;
import cn.lwccxy.campusloop.system.admin.domain.vo.AdminAuditLogVO;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.stereotype.Service;
/** AuditLogServiceImpl：业务服务实现。 */
@Service
public class AuditLogServiceImpl implements AuditLogService {
    private final AdminAuditLogMapper mapper;

    public AuditLogServiceImpl(AdminAuditLogMapper mapper) {
        this.mapper = mapper;
    }
    /** 写入管理员审计记录。 */

    @Override
    public void record(long operatorId, String targetType, long targetId,
                       String action, String result, String reason) {
        AdminAuditLog log = new AdminAuditLog();
        log.setOperatorId(operatorId);
        log.setTargetType(targetType);
        log.setTargetId(targetId);
        log.setAction(action);
        log.setResult(result);
        log.setReason(reason);
        if (mapper.insert(log) != 1) {
            throw new IllegalStateException("Unable to write admin audit log");
        }
    }
    /** 按查询条件分页返回授权范围内的数据。 */

    @Override
    public PageResponse<AdminAuditLogVO> page(long pageNo, long pageSize, String targetType, Long operatorId) {
        long safePage = Math.max(1, pageNo);
        long safeSize = Math.min(PageResponse.MAX_PAGE_SIZE, Math.max(1, pageSize));
        String normalizedTargetType = targetType == null ? null : targetType.trim();
        LambdaQueryWrapper<AdminAuditLog> query = new LambdaQueryWrapper<AdminAuditLog>()
                .eq(normalizedTargetType != null && !normalizedTargetType.isBlank(), AdminAuditLog::getTargetType, normalizedTargetType)
                .eq(operatorId != null, AdminAuditLog::getOperatorId, operatorId)
                .orderByDesc(AdminAuditLog::getCreatedAt);
        Page<AdminAuditLog> result = mapper.selectPage(new Page<>(safePage, safeSize), query);
        return PageResponse.success(result.getRecords().stream().map(this::toVO).toList(),
                result.getCurrent(), result.getTotal(), safeSize);
    }

    private AdminAuditLogVO toVO(AdminAuditLog log) {
        return AdminAuditLogVO.builder().id(log.getId()).operatorId(log.getOperatorId())
                .targetType(log.getTargetType()).targetId(log.getTargetId()).action(log.getAction())
                .result(log.getResult()).reason(log.getReason()).requestId(log.getRequestId())
                .createdAt(log.getCreatedAt()).build();
    }
}
