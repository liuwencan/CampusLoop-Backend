package cn.lwccxy.campusloop.business.item.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;
/** ContentModerationRecord：业务数据实体。 */
@Data
@TableName("content_moderation_record")
public class ContentModerationRecord {
    /** 数据库记录的唯一主键编号。 */
    @TableId(type = IdType.AUTO)
    private Long id;
    /** 被操作目标的业务类型。 */
    private String targetType;
    /** 被操作目标的编号。 */
    private Long targetId;
    /** stage 字段，用于保存当前对象的对应业务数据。 */
    private String stage;
    /** decision 字段，用于保存当前对象的对应业务数据。 */
    private String decision;
    /** contentVersion 字段，用于保存当前对象的对应业务数据。 */
    private Integer contentVersion;
    /** 操作或审核原因说明。 */
    private String reason;
    /** 执行后台操作的管理员编号。 */
    private Long operatorId;
    /** 记录创建时间。 */
    private LocalDateTime createdAt;
}
