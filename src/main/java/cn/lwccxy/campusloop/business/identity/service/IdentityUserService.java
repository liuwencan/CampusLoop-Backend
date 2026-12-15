package cn.lwccxy.campusloop.business.identity.service;

import com.baomidou.mybatisplus.extension.service.IService;
import cn.lwccxy.campusloop.business.identity.domain.dto.ChangePasswordRequest;
import cn.lwccxy.campusloop.business.identity.domain.dto.LoginRequest;
import cn.lwccxy.campusloop.business.identity.domain.dto.RegisterRequest;
import cn.lwccxy.campusloop.business.identity.domain.dto.UpdateProfileRequest;
import cn.lwccxy.campusloop.business.identity.domain.entity.SysUser;
import cn.lwccxy.campusloop.business.identity.domain.vo.LoginVO;
import cn.lwccxy.campusloop.business.identity.domain.vo.UserProfileVO;
/** IdentityUserService：业务服务接口。 */
public interface IdentityUserService extends IService<SysUser> {
    SysUser register(RegisterRequest request);

    LoginVO login(LoginRequest request);

    void logout();

    UserProfileVO currentProfile();

    UserProfileVO updateProfile(UpdateProfileRequest request);

    /** 校验本人手机号的 Redis 短信验证码后设置或修改密码，并注销账号会话。 */
    void changePassword(ChangePasswordRequest request);
}
