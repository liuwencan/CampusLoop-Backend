package cn.lwccxy.campusloop.common.security;

import cn.lwccxy.campusloop.business.identity.domain.entity.CampusIdentityVerification;
import cn.lwccxy.campusloop.business.identity.domain.entity.SysUser;
import cn.lwccxy.campusloop.business.identity.domain.entity.UserIdentityVerification;
import cn.lwccxy.campusloop.business.identity.mapper.CampusIdentityVerificationMapper;
import cn.lwccxy.campusloop.business.identity.mapper.SysUserMapper;
import cn.lwccxy.campusloop.business.identity.mapper.UserIdentityVerificationMapper;
import cn.lwccxy.campusloop.common.enums.AccountStatus;
import cn.lwccxy.campusloop.common.enums.VerificationStatus;
import cn.lwccxy.campusloop.common.exception.BizException;
import org.springframework.stereotype.Component;

import java.util.Objects;
/** TradeEligibilityService：安全组件。 */
@Component
public class TradeEligibilityService {
    private final SysUserMapper userMapper;
    private final CampusIdentityVerificationMapper campusIdentityMapper;
    private final UserIdentityVerificationMapper realIdentityMapper;

    public TradeEligibilityService(SysUserMapper userMapper,
                                   CampusIdentityVerificationMapper campusIdentityMapper,
                                   UserIdentityVerificationMapper realIdentityMapper) {
        this.userMapper = userMapper;
        this.campusIdentityMapper = campusIdentityMapper;
        this.realIdentityMapper = realIdentityMapper;
    }

    /** 校验账号状态及校园身份、实名认证是否均满足交易要求。
     * @param userId 待校验的用户编号
     * @throws BizException 账号不可用或任一认证未通过时抛出
     */
    public void assertEligible(long userId) {
        SysUser user = userMapper.selectById(userId);
        if (user == null || "SYSTEM".equals(user.getRole()) || !AccountStatus.ACTIVE.name().equals(user.getAccountStatus())) {
            throw new BizException("AUTH_FORBIDDEN", "账号当前不可进行交易");
        }
        CampusIdentityVerification campus = campusIdentityMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<CampusIdentityVerification>()
                        .eq(CampusIdentityVerification::getUserId, userId));
        UserIdentityVerification real = realIdentityMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<UserIdentityVerification>()
                        .eq(UserIdentityVerification::getUserId, userId));
        if (campus == null || real == null
                || !VerificationStatus.VERIFIED.name().equals(campus.getStatus())
                || !VerificationStatus.VERIFIED.name().equals(real.getStatus())) {
            throw new BizException("AUTH_VERIFICATION_REQUIRED", "请先完成校园身份和实名认证");
        }
    }
}
