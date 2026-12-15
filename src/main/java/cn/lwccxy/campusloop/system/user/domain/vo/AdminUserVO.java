package cn.lwccxy.campusloop.system.user.domain.vo;

import cn.lwccxy.campusloop.business.identity.domain.entity.SysUser;

import java.time.LocalDateTime;

/** 不返回密码摘要和身份证原文。 */
public record AdminUserVO(
        Long id,
        String username,
        String nickname,
        String avatarUrl,
        String phone,
        String role,
        String accountStatus,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
    public static AdminUserVO from(SysUser u) {
        return new AdminUserVO(
                u.getId(),
                u.getUsername(),
                u.getNickname(),
                u.getAvatarUrl(),
                u.getPhone(),
                u.getRole(),
                u.getAccountStatus(),
                u.getCreatedAt(),
                u.getUpdatedAt());
    }
}
