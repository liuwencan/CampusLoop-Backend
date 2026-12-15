package cn.lwccxy.campusloop.business.identity.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDateTime;
/** CampusIdentityVerification：业务数据实体。 */
@Data
@TableName("campus_identity_verification")
public class CampusIdentityVerification {
    /** 数据库记录的唯一主键编号。 */
    @TableId(type = IdType.AUTO)
    private Long id;
    /** 关联用户编号。 */
    private Long userId;
    /** 学号，明文保存。 */
    private String studentNumber;
    /** 真实姓名，明文保存。 */
    private String realName;
    /** 学校名称。 */
    private String schoolName;
    /** 校区名称。 */
    private String campusName;
    /** 认证、审核或业务记录的当前状态。 */
    private String status;
    /** 管理员审核意见或拒绝原因。 */
    private String reviewReason;
    /** 执行审核操作的管理员用户编号。 */
    private Long reviewedBy;
    /** 审核操作完成时间。 */
    private LocalDateTime reviewedAt;
    /** 记录创建时间。 */
    private LocalDateTime createdAt;
    /** 记录最近更新时间。 */
    private LocalDateTime updatedAt;
    /** 并发更新使用的乐观锁版本号。 */
    @Version
    private Integer version;
}
