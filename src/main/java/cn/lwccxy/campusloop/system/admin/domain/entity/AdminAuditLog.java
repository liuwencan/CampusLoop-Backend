package cn.lwccxy.campusloop.system.admin.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;
/** AdminAuditLog：业务数据实体。 */
@Data
@TableName("admin_audit_log")
public class AdminAuditLog {
    /** 数据库记录的唯一主键编号。 */
    @TableId(type = IdType.AUTO)
    private Long id;
    /** 执行后台操作的管理员编号。 */
    private Long operatorId;
    /** 被操作目标的业务类型。 */
    private String targetType;
    /** 被操作目标的编号。 */
    private Long targetId;
    /** 执行的后台管理动作。 */
    private String action;
    /** 后台操作的执行结果。 */
    private String result;
    /** 操作或审核原因说明。 */
    private String reason;
    /** 用于关联日志的请求追踪编号。 */
    private String requestId;
    /** 记录创建时间。 */
    private LocalDateTime createdAt;
}
