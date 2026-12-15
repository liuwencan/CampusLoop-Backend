package cn.lwccxy.campusloop.common.security;

import cn.lwccxy.campusloop.business.identity.domain.entity.SysUser;
import cn.lwccxy.campusloop.business.identity.mapper.SysUserMapper;
import cn.dev33.satoken.stp.StpInterface;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

/** 从数据库用户记录提供 Sa-Token 角色，客户端不能自行声明角色。 */
@Component
public class DatabaseStpInterface implements StpInterface {
    private final SysUserMapper userMapper;

    public DatabaseStpInterface(SysUserMapper userMapper) {
        this.userMapper = userMapper;
    }
    /** 返回平台固定角色权限列表。 */

    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        return Collections.emptyList();
    }
    /** 从数据库读取 Sa-Token 角色。 */

    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        SysUser user = userMapper.selectById(Long.parseLong(String.valueOf(loginId)));
        if (user == null || user.getRole() == null) {
            return Collections.emptyList();
        }
        return List.of(user.getRole());
    }
}
