package cn.lwccxy.campusloop.system.admin.domain.vo;

import lombok.Builder;
import lombok.Value;

import java.time.LocalDateTime;
/** AdminAuditLogVO：接口响应数据。 */
@Value
@Builder
public class AdminAuditLogVO {
    Long id;
    Long operatorId;
    String targetType;
    Long targetId;
    String action;
    String result;
    String reason;
    String requestId;
    LocalDateTime createdAt;
}
