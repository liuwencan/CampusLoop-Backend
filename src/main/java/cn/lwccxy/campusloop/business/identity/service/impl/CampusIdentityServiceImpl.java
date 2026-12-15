package cn.lwccxy.campusloop.business.identity.service.impl;

import org.springframework.context.ApplicationEventPublisher;
import cn.lwccxy.campusloop.business.notice.NoticeEvents;
import cn.lwccxy.campusloop.business.identity.domain.dto.ReviewDecisionRequest;
import cn.lwccxy.campusloop.business.identity.domain.dto.SubmitManualCampusVerificationRequest;
import cn.lwccxy.campusloop.business.identity.domain.entity.CampusIdentityVerification;
import cn.lwccxy.campusloop.business.identity.domain.vo.CampusIdentityReviewVO;
import cn.lwccxy.campusloop.business.identity.domain.vo.CampusIdentityVO;
import cn.lwccxy.campusloop.business.identity.mapper.CampusIdentityVerificationMapper;
import cn.lwccxy.campusloop.business.identity.service.CampusIdentityService;
import cn.lwccxy.campusloop.common.enums.VerificationStatus;
import cn.lwccxy.campusloop.common.exception.BizException;
import cn.lwccxy.campusloop.common.security.CurrentUserContext;
import cn.lwccxy.campusloop.system.admin.service.AuditLogService;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/** 校园身份资料明文保存，仅由管理员人工审核。 */
@Service
public class CampusIdentityServiceImpl extends ServiceImpl<CampusIdentityVerificationMapper, CampusIdentityVerification>
        implements CampusIdentityService {
    private final ApplicationEventPublisher events;
    private final CurrentUserContext currentUser;
    private final AuditLogService auditLogService;

    public CampusIdentityServiceImpl(CurrentUserContext currentUser, AuditLogService auditLogService, ApplicationEventPublisher events) {
        this.events = events;
        this.currentUser = currentUser;
        this.auditLogService = auditLogService;
    }

    @Override
    public CampusIdentityVO currentStatus() {
        CampusIdentityVerification item = lambdaQuery()
                .eq(CampusIdentityVerification::getUserId, currentUser.requireUserId()).one();
        return item == null ? CampusIdentityVO.builder().status(VerificationStatus.PENDING.name()).build() : toVO(item);
    }

    @Override
    @Transactional
    public CampusIdentityVO submitManualApplication(SubmitManualCampusVerificationRequest request) {
        long userId = currentUser.requireUserId();
        CampusIdentityVerification item = lambdaQuery()
                .eq(CampusIdentityVerification::getUserId, userId).one();
        if (item != null && VerificationStatus.VERIFIED.name().equals(item.getStatus())) {
            throw new BizException("IDENTITY_ALREADY_VERIFIED", "校园身份认证已经通过");
        }
        boolean newApplication = item == null;
        if (newApplication) {
            item = new CampusIdentityVerification();
            item.setUserId(userId);
        }
        String previousStatus = item.getStatus();
        item.setStudentNumber(request.getStudentNumber().trim());
        item.setRealName(request.getRealName().trim());
        item.setSchoolName(request.getSchoolName().trim());
        item.setCampusName(request.getCampusName().trim());
        item.setStatus(VerificationStatus.PENDING.name());
        item.setReviewReason(null);
        item.setReviewedBy(null);
        item.setReviewedAt(null);
        try {
            if (newApplication) {
                save(item);
            } else {
                // 同时提交或审核时只允许一个版本成功；重提时显式清空旧审核字段。
                boolean updated = update(new LambdaUpdateWrapper<CampusIdentityVerification>()
                        .eq(CampusIdentityVerification::getId, item.getId())
                        .eq(CampusIdentityVerification::getStatus, previousStatus)
                        .eq(CampusIdentityVerification::getVersion, item.getVersion())
                        .set(CampusIdentityVerification::getStudentNumber, item.getStudentNumber())
                        .set(CampusIdentityVerification::getRealName, item.getRealName())
                        .set(CampusIdentityVerification::getSchoolName, item.getSchoolName())
                        .set(CampusIdentityVerification::getCampusName, item.getCampusName())
                        .set(CampusIdentityVerification::getStatus, item.getStatus())
                        .set(CampusIdentityVerification::getReviewReason, null)
                        .set(CampusIdentityVerification::getReviewedBy, null)
                        .set(CampusIdentityVerification::getReviewedAt, null)
                        .set(CampusIdentityVerification::getUpdatedAt, LocalDateTime.now())
                        .setSql("version = version + 1"));
                if (!updated) {
                    throw new BizException("RESOURCE_CONFLICT", "认证申请已更新，请刷新后重试");
                }
            }
        } catch (DuplicateKeyException ex) {
            throw new BizException("RESOURCE_CONFLICT", "该用户已提交认证申请，请刷新后重试");
        }
        return toVO(item);
    }

    @Override
    public List<CampusIdentityReviewVO> pendingReviews() {
        return lambdaQuery().eq(CampusIdentityVerification::getStatus, VerificationStatus.PENDING.name())
                .orderByAsc(CampusIdentityVerification::getCreatedAt).list().stream()
                .map(this::toReviewVO).toList();
    }

    @Override
    @Transactional
    public CampusIdentityReviewVO review(long id, boolean approve, ReviewDecisionRequest request, long operatorId) {
        CampusIdentityVerification item = getById(id);
        if (item == null) {
            throw new BizException("RESOURCE_NOT_FOUND", "认证申请不存在");
        }
        String result = approve ? VerificationStatus.VERIFIED.name() : VerificationStatus.REJECTED.name();
        String reason = request.getReason().trim();
        LocalDateTime reviewedAt = LocalDateTime.now();
        boolean updated = update(new LambdaUpdateWrapper<CampusIdentityVerification>()
                .eq(CampusIdentityVerification::getId, id)
                .eq(CampusIdentityVerification::getStatus, VerificationStatus.PENDING.name())
                .eq(CampusIdentityVerification::getVersion, item.getVersion())
                .set(CampusIdentityVerification::getStatus, result)
                .set(CampusIdentityVerification::getReviewReason, reason)
                .set(CampusIdentityVerification::getReviewedBy, operatorId)
                .set(CampusIdentityVerification::getReviewedAt, reviewedAt)
                .set(CampusIdentityVerification::getUpdatedAt, reviewedAt)
                .setSql("version = version + 1"));
        if (!updated) {
            throw new BizException("RESOURCE_CONFLICT", "认证申请已被处理或资料已更新，请刷新后重试");
        }
        auditLogService.record(operatorId, "CAMPUS_IDENTITY", id, approve ? "APPROVE" : "REJECT", result, reason);
        events.publishEvent(new NoticeEvents.Identity(item.getUserId(), id, item.getVersion(), true, approve, reason));
        item.setStatus(result);
        item.setReviewReason(reason);
        return toReviewVO(item);
    }

    private CampusIdentityVO toVO(CampusIdentityVerification item) {
        return CampusIdentityVO.builder().status(item.getStatus())
                .studentNumber(item.getStudentNumber()).realName(item.getRealName())
                .schoolName(item.getSchoolName()).campusName(item.getCampusName())
                .reviewReason(item.getReviewReason()).build();
    }

    private CampusIdentityReviewVO toReviewVO(CampusIdentityVerification item) {
        return CampusIdentityReviewVO.builder().id(item.getId()).userId(item.getUserId())
                .status(item.getStatus()).studentNumber(item.getStudentNumber()).realName(item.getRealName())
                .schoolName(item.getSchoolName()).campusName(item.getCampusName())
                .reviewReason(item.getReviewReason()).build();
    }
}
