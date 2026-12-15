package cn.lwccxy.campusloop.system.user.domain.vo;

public record AdminUserDetailVO(
        AdminUserVO user,
        String campusIdentityStatus,
        String realIdentityStatus,
        String schoolName,
        String campusName,
        long itemCount,
        long buyingOrderCount,
        long sellingOrderCount) {}
