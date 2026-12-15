package cn.lwccxy.campusloop.business.identity.service.impl;

import org.springframework.context.ApplicationEventPublisher;
import cn.lwccxy.campusloop.business.notice.NoticeEvents;
import cn.lwccxy.campusloop.business.identity.domain.dto.SubmitRealIdentityRequest;
import cn.lwccxy.campusloop.business.identity.domain.entity.UserIdentityVerification;
import cn.lwccxy.campusloop.business.identity.domain.vo.RealIdentityVO;
import cn.lwccxy.campusloop.business.identity.domain.vo.RealIdentityReviewVO;
import cn.lwccxy.campusloop.business.identity.mapper.UserIdentityVerificationMapper;
import cn.lwccxy.campusloop.business.identity.service.RealIdentityService;
import cn.lwccxy.campusloop.common.enums.VerificationStatus;
import cn.lwccxy.campusloop.common.exception.BizException;
import cn.lwccxy.campusloop.common.security.CurrentUserContext;
import cn.lwccxy.campusloop.common.security.EncryptionUtils;
import cn.lwccxy.campusloop.common.utils.HttpUtils;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.apache.http.HttpResponse;
import org.apache.http.util.EntityUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import cn.lwccxy.campusloop.business.identity.domain.dto.ReviewDecisionRequest;
import cn.lwccxy.campusloop.system.admin.service.AuditLogService;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static cn.lwccxy.campusloop.common.enums.ResponseCodeEnum.IDENTITY_FAILED;

/** RealIdentityServiceImpl：业务服务实现。 */
@Service
public class RealIdentityServiceImpl extends ServiceImpl<UserIdentityVerificationMapper, UserIdentityVerification>
        implements RealIdentityService {
    private final ApplicationEventPublisher events;
    private final CurrentUserContext currentUser;
    private final EncryptionUtils encryptionUtils;
    private final AuditLogService auditLogService;

    public RealIdentityServiceImpl(CurrentUserContext currentUser, EncryptionUtils encryptionUtils,
                                   AuditLogService auditLogService, ApplicationEventPublisher events) {
        this.events = events;
        this.currentUser = currentUser;
        this.encryptionUtils = encryptionUtils;
        this.auditLogService = auditLogService;
    }
    /** 加密保存提交的实名认证资料并创建审核申请。 */

    @Override
    @Transactional
    public RealIdentityVO submit(SubmitRealIdentityRequest request) {
        // 1. 调用阿里云第三方的二要素身份核验接口
        boolean isValid = validRealIdentity(request.getRealName(), request.getIdNumber());
        if (!isValid) {
            // 核验失败抛出异常
            throw new BizException(IDENTITY_FAILED);
        }

        long userId = currentUser.requireUserId();
        UserIdentityVerification verification = lambdaQuery()
                .eq(UserIdentityVerification::getUserId, userId).one();
        if (verification == null) {
            verification = new UserIdentityVerification();
            verification.setUserId(userId);
        } else if (VerificationStatus.VERIFIED.name().equals(verification.getStatus())) {
            throw new BizException("IDENTITY_ALREADY_VERIFIED", "实名认证已经通过");
        }

        String idNumber = request.getIdNumber().trim().toUpperCase(java.util.Locale.ROOT);
        verification.setRealName(encryptionUtils.encrypt(request.getRealName().trim()));
        verification.setIdNumber(encryptionUtils.encrypt(idNumber));
        verification.setStatus(VerificationStatus.VERIFIED.name());
        verification.setReviewReason("经第三方接口核验一致");
        verification.setReviewedBy(null);
        verification.setReviewedAt(LocalDateTime.now());
        try {
            if (!saveOrUpdate(verification)) throw new BizException("RESOURCE_CONFLICT", "认证记录已更新");
        } catch (DuplicateKeyException ex) {
            throw new BizException("RESOURCE_CONFLICT", "该用户已提交认证申请，请刷新后重试");
        }
        events.publishEvent(new NoticeEvents.Identity(userId, verification.getId(), verification.getVersion(), false, true, null));
        return toVO(verification);
    }
    /** 查询当前登录用户的认证状态。 */

    @Override
    public RealIdentityVO currentStatus() {
        UserIdentityVerification verification = lambdaQuery()
                .eq(UserIdentityVerification::getUserId, currentUser.requireUserId()).one();
        return verification == null
                ? RealIdentityVO.builder().status(VerificationStatus.PENDING.name()).build()
                : toVO(verification);
    }

    private RealIdentityVO toVO(UserIdentityVerification verification) {
        return RealIdentityVO.builder()
                .status(verification.getStatus())
                .maskedIdNumber(mask(verification.getIdNumber()))
                .reviewReason(verification.getReviewReason())
                .build();
    }
    /** 按创建时间查询待管理员审核的申请。 */

    @Override
    public List<RealIdentityReviewVO> pendingReviews() {
        return lambdaQuery().eq(UserIdentityVerification::getStatus, VerificationStatus.PENDING.name())
                .orderByAsc(UserIdentityVerification::getCreatedAt).list().stream()
                .map(item -> RealIdentityReviewVO.builder().id(item.getId()).userId(item.getUserId())
                        .status(item.getStatus()).maskedIdNumber(mask(item.getIdNumber()))
                        .reviewReason(item.getReviewReason()).build()).toList();
    }
    /** 按审核结论更新申请状态并写入管理员审计记录。 */

    @Override
    @Transactional
    public RealIdentityReviewVO review(long id, boolean approve, ReviewDecisionRequest request, long operatorId) {
        UserIdentityVerification item = getById(id);
        if (item == null) {
            throw new BizException("RESOURCE_NOT_FOUND", "实名认证申请不存在");
        }
        String result = approve ? VerificationStatus.VERIFIED.name() : VerificationStatus.REJECTED.name();
        UserIdentityVerification update = new UserIdentityVerification();
        update.setStatus(result);
        update.setReviewReason(request.getReason().trim());
        update.setReviewedBy(operatorId);
        update.setReviewedAt(java.time.LocalDateTime.now());
        if (!update(update, new LambdaUpdateWrapper<UserIdentityVerification>()
                .eq(UserIdentityVerification::getId, id)
                .eq(UserIdentityVerification::getVersion, item.getVersion())
                .setSql("version = version + 1")
                .eq(UserIdentityVerification::getStatus, VerificationStatus.PENDING.name()))) {
            throw new BizException("RESOURCE_CONFLICT", "实名认证申请已被处理");
        }
        auditLogService.record(operatorId, "REAL_IDENTITY", id,
                approve ? "APPROVE" : "REJECT", result, request.getReason().trim());
        events.publishEvent(new NoticeEvents.Identity(item.getUserId(), id, item.getVersion(), false, approve, request.getReason().trim()));
        return RealIdentityReviewVO.builder().id(item.getId()).userId(item.getUserId())
                .status(result).maskedIdNumber(mask(item.getIdNumber()))
                .reviewReason(request.getReason().trim()).build();
    }

    private String mask(String encryptedIdNumber) {
        String idNumber = encryptionUtils.decrypt(encryptedIdNumber);
        return idNumber == null ? null : "*".repeat(idNumber.length() - 4)
                + idNumber.substring(idNumber.length() - 4);
    }


    /**
     * 核验身份
     * @param realName
     * @param idCard
     * @return
     */
    private boolean validRealIdentity(String realName, String idCard) {
        String host = "https://authen.market.alicloudapi.com";
        String path = "/lundear/idcard";
        String method = "GET";
        String appcode = "1ae7ad9f4be541c69ef01c16f300c4a3";
        Map<String, String> headers = new HashMap<String, String>();
        //最后在header中的格式(中间是英文空格)为Authorization:APPCODE 83359fd73fe94948385f570e3c139105
        headers.put("Authorization", "APPCODE " + appcode);
        Map<String, String> querys = new HashMap<String, String>();
        querys.put("idcard", idCard);
        querys.put("name", realName);

        try {
            /**
             * 重要提示如下:
             * HttpUtils请从
             * https://github.com/aliyun/api-gateway-demo-sign-java/blob/master/src/main/java/com/aliyun/api/gateway/demo/util/HttpUtils.java
             * 下载
             *
             * 相应的依赖请参照
             * https://github.com/aliyun/api-gateway-demo-sign-java/blob/master/pom.xml
             */
            HttpResponse response = HttpUtils.doGet(host, path, method, headers, querys);
            System.out.println(response.toString());
            //获取response的body
            System.out.println(EntityUtils.toString(response.getEntity()));
            return true;
        } catch (Exception e) {
            e.printStackTrace();
        }
        return false;
    }
}
