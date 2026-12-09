package cn.lwccxy.campusloop.system.admin.service;

import cn.lwccxy.campusloop.common.response.PageResponse;
import cn.lwccxy.campusloop.system.admin.domain.vo.AdminAuditLogVO;
/** AuditLogService：业务服务接口。 */
public interface AuditLogService {
    /** 写入管理员审计记录。 */
    void record(long operatorId, String targetType, long targetId, String action, String result, String reason);

    /** 分页查询审计记录。 */
    PageResponse<AdminAuditLogVO> page(long pageNo, long pageSize, String targetType, Long operatorId);
}
