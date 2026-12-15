package cn.lwccxy.campusloop.business.identity.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDateTime;
/** SysUser：业务数据实体。 */
@Data
@TableName("sys_user")
public class SysUser {
    /** 数据库记录的唯一主键编号。 */
    @TableId(type = IdType.AUTO)
    private Long id;
    /** 用户登录账号名。 */
    private String username;
    /** 使用 BCrypt 保存的密码摘要，不保存明文密码。 */
    private String passwordHash;
    /** 用户公开昵称。 */
    private String nickname;
    /** 头像图片的完整 URL。 */
    @TableField("avatar_url")
    private String avatarUrl;
    /** 手机号原文，注册时直接保存。 */
    private String phone;
    /** 由服务端管理的固定用户角色。 */
    private String role;
    /** 用户账号当前状态。 */
    private String accountStatus;
    /** 并发更新使用的乐观锁版本号。 */
    @Version
    private Integer version;
    /** 记录创建时间。 */
    private LocalDateTime createdAt;
    /** 记录最近更新时间。 */
    private LocalDateTime updatedAt;
}
