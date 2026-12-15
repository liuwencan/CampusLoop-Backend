package cn.lwccxy.campusloop.business.identity.service.impl;

import cn.lwccxy.campusloop.business.identity.domain.dto.ChangePasswordRequest;
import cn.lwccxy.campusloop.business.identity.domain.dto.LoginRequest;
import cn.lwccxy.campusloop.business.identity.domain.dto.RegisterRequest;
import cn.lwccxy.campusloop.business.identity.domain.dto.UpdateProfileRequest;
import cn.lwccxy.campusloop.business.identity.domain.entity.SysUser;
import cn.lwccxy.campusloop.business.identity.domain.vo.LoginVO;
import cn.lwccxy.campusloop.business.identity.domain.vo.UserProfileVO;
import cn.lwccxy.campusloop.business.identity.mapper.SysUserMapper;
import cn.lwccxy.campusloop.business.identity.mapper.CampusIdentityVerificationMapper;
import cn.lwccxy.campusloop.business.identity.mapper.UserIdentityVerificationMapper;
import cn.lwccxy.campusloop.business.identity.service.IdentityUserService;
import cn.lwccxy.campusloop.common.enums.AccountStatus;
import cn.lwccxy.campusloop.common.enums.UserRole;
import cn.lwccxy.campusloop.common.exception.BizException;
import cn.lwccxy.campusloop.common.exception.CommonErrorCode;
import cn.lwccxy.campusloop.common.security.SessionManager;
import cn.lwccxy.campusloop.common.sms.VerificationCodeService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** IdentityUserServiceImpl：业务服务实现。 */
@Service
public class IdentityUserServiceImpl extends ServiceImpl<SysUserMapper, SysUser>
        implements IdentityUserService {

    private final PasswordEncoder passwordEncoder;
    private final SessionManager sessionManager;
    private final CampusIdentityVerificationMapper campusIdentityMapper;
    private final UserIdentityVerificationMapper realIdentityMapper;
    private final VerificationCodeService verificationCodeService;
    @Value("${campusloop.image.default-avatar-url:http://119.29.203.49:9011/campusloop/community/avatar/20260505/defaultAvatar2.png}")
    private String defaultAvatarUrl;

    public IdentityUserServiceImpl(PasswordEncoder passwordEncoder, SessionManager sessionManager,
                                   CampusIdentityVerificationMapper campusIdentityMapper,
                                   UserIdentityVerificationMapper realIdentityMapper,
                                   VerificationCodeService verificationCodeService) {
        this.passwordEncoder = passwordEncoder;
        this.sessionManager = sessionManager;
        this.campusIdentityMapper = campusIdentityMapper;
        this.realIdentityMapper = realIdentityMapper;
        this.verificationCodeService = verificationCodeService;
    }
    /** 校验注册信息并创建普通用户账号。 */

    @Override
    public SysUser register(RegisterRequest request) {
        String phone = normalizePhone(request.getPhone());
        if (!verificationCodeService.verifyAndConsume(phone, request.getCode())) {
            throw new BizException("PHONE_CODE_INVALID", "验证码错误或已过期");
        }
        if (findByPhone(phone) != null) {
            throw new BizException("USER_ALREADY_EXISTS", "账号已存在");
        }
        SysUser user = new SysUser();
        user.setPhone(phone);
        user.setNickname("循物" + String.format("%06d", java.util.concurrent.ThreadLocalRandom.current().nextInt(1_000_000)));
        user.setAvatarUrl(defaultAvatarUrl);
        user.setRole(UserRole.USER.name());
        user.setAccountStatus(AccountStatus.ACTIVE.name());
        try {
            save(user);
        } catch (DuplicateKeyException ex) {
            throw new BizException("USER_ALREADY_EXISTS", "账号已存在");
        }
        return user;
    }


    /** 验证账号凭据并创建登录会话。 */

    @Override
    public LoginVO login(LoginRequest request) {
        String mode = request.getLoginMode();
        SysUser user;
        if ("PHONE_PASSWORD".equals(mode)) {
            // 手机号 + 密码登录
            user = findByPhone(request.getPhone());
            if (user == null || user.getPasswordHash() == null
                    || !passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
                throw new BizException(CommonErrorCode.AUTH_INVALID_CREDENTIALS);
            }
        } else if ("PHONE_CODE".equals(mode)) {
            // 手机号 + 验证码登录
            String phone = normalizePhone(request.getPhone());
            // 先校验并消费 Redis 验证码，通过后才允许查询手机号对应的账号。
            if (request.getCode() == null || !request.getCode().matches("\\d{6}")
                    || !verificationCodeService.verifyAndConsume(phone, request.getCode())) {
                throw new BizException("PHONE_CODE_INVALID", "验证码错误或已过期");
            }
            user = findByPhone(phone);
            if (user == null) {
                throw new BizException(CommonErrorCode.AUTH_INVALID_CREDENTIALS);
            }
        } else if ("USERNAME_PASSWORD".equals(mode)) {
            user = request.getUsername() == null ? null
                    : lambdaQuery().eq(SysUser::getUsername, request.getUsername().trim()).one();
            if (user == null || user.getPasswordHash() == null
                    || !passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
                throw new BizException(CommonErrorCode.AUTH_INVALID_CREDENTIALS);
            }
        } else {
            throw new BizException(CommonErrorCode.AUTH_INVALID_CREDENTIALS);
        }
        if (!AccountStatus.ACTIVE.name().equals(user.getAccountStatus()) || "AI".equals(user.getRole()) || "SYSTEM".equals(user.getRole())) {
            throw new BizException(CommonErrorCode.AUTH_FORBIDDEN);
        }
        String token = sessionManager.login(user.getId());
        return LoginVO.builder()
                .userId(user.getId())
                .token(token)
                .profile(toProfile(user))
                .build();
    }
    /** 注销当前登录会话。 */

    @Override
    public void logout() {
        sessionManager.logoutCurrent();
    }
    /** 读取当前登录用户的脱敏资料和认证状态。 */

    @Override
    public UserProfileVO currentProfile() {
        return toProfile(requireCurrentUser());
    }
    /** 更新当前用户允许修改的个人资料字段。 */

    @Override
    @Transactional
    public UserProfileVO updateProfile(UpdateProfileRequest request) {
        SysUser user = requireCurrentUser();
        if (request.getUsername() != null) {
            String username = request.getUsername().trim();
            if (!username.isEmpty() && lambdaQuery().eq(SysUser::getUsername, username)
                    .ne(SysUser::getId, user.getId()).exists()) {
                throw new BizException("USER_ALREADY_EXISTS", "账号已存在");
            }
            user.setUsername(username.isEmpty() ? null : username);
        }
        if (request.getNickname() != null) {
            user.setNickname(request.getNickname().trim());
        }
        if (request.getAvatarUrl() != null) {
            user.setAvatarUrl(request.getAvatarUrl());
        }
        updateById(user);
        return toProfile(user);
    }
    /** 先消费 Redis 短信验证码，再校验本人手机号并更新密码。 */

    @Override
    @Transactional
    public void changePassword(ChangePasswordRequest request) {
        String phone = normalizePhone(request.getPhone());
        if (request.getCode() == null || !request.getCode().matches("\\d{6}")
                || !verificationCodeService.verifyAndConsume(phone, request.getCode())) {
            throw new BizException("PHONE_CODE_INVALID", "验证码错误或已过期");
        }
        SysUser user = requireCurrentUser();
        if (!phone.equals(user.getPhone())) {
            throw new BizException("AUTH_FORBIDDEN", "手机号与当前账号绑定的手机号不一致");
        }
        // 仅更新密码，避免覆盖同时修改的资料或手机号。
        SysUser update = new SysUser();
        update.setId(user.getId());
        update.setVersion(user.getVersion());
        update.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        if (!updateById(update)) {
            throw new BizException("RESOURCE_CONFLICT", "账号资料已更新，请重新获取验证码后重试");
        }
        sessionManager.logoutUser(user.getId());
    }

    private SysUser requireCurrentUser() {
        long userId = cn.dev33.satoken.stp.StpUtil.getLoginIdAsLong();
        SysUser user = getById(userId);
        if (user == null) {
            sessionManager.logoutCurrent();
            throw new BizException(CommonErrorCode.AUTH_NOT_LOGIN);
        }
        if ("SYSTEM".equals(user.getRole())) throw new BizException(CommonErrorCode.AUTH_FORBIDDEN);
        return user;
    }

    private SysUser findByPhone(String phone) {
        String normalizedPhone = normalizePhone(phone);
        if (!normalizedPhone.matches("^1[3-9]\\d{9}$")) {
            throw new BizException(CommonErrorCode.INVALID_ARGUMENT);
        }
        return lambdaQuery().eq(SysUser::getPhone, normalizedPhone).one();
    }

    private String normalizePhone(String phone) {
        return phone == null ? "" : phone.trim();
    }

    private UserProfileVO toProfile(SysUser user) {
        cn.lwccxy.campusloop.business.identity.domain.entity.CampusIdentityVerification campusIdentity =
                campusIdentityMapper.selectOne(new com.baomidou.mybatisplus.core.conditions.query
                        .LambdaQueryWrapper<cn.lwccxy.campusloop.business.identity.domain.entity.CampusIdentityVerification>()
                        .eq(cn.lwccxy.campusloop.business.identity.domain.entity.CampusIdentityVerification::getUserId,
                                user.getId()));
        cn.lwccxy.campusloop.business.identity.domain.entity.UserIdentityVerification realIdentity =
                realIdentityMapper.selectOne(new com.baomidou.mybatisplus.core.conditions.query
                        .LambdaQueryWrapper<cn.lwccxy.campusloop.business.identity.domain.entity.UserIdentityVerification>()
                        .eq(cn.lwccxy.campusloop.business.identity.domain.entity.UserIdentityVerification::getUserId,
                                user.getId()));
        return UserProfileVO.builder()
                .id(user.getId())
                .username(user.getUsername())
                .nickname(user.getNickname())
                .avatarUrl(user.getAvatarUrl())
                .role(user.getRole())
                .accountStatus(user.getAccountStatus())
                .campusIdentityStatus(campusIdentity == null ? "PENDING" : campusIdentity.getStatus())
                .realIdentityStatus(realIdentity == null ? "PENDING" : realIdentity.getStatus())
                .build();
    }
}
