package cn.lwccxy.campusloop.business.identity.service;

import com.baomidou.mybatisplus.extension.service.IService;
import cn.lwccxy.campusloop.business.identity.domain.dto.SubmitManualCampusVerificationRequest;
import cn.lwccxy.campusloop.business.identity.domain.entity.CampusIdentityVerification;
import cn.lwccxy.campusloop.business.identity.domain.vo.CampusIdentityVO;
import cn.lwccxy.campusloop.business.identity.domain.vo.CampusIdentityReviewVO;
import cn.lwccxy.campusloop.business.identity.domain.dto.ReviewDecisionRequest;

import java.util.List;
/** CampusIdentityService：业务服务接口。 */
public interface CampusIdentityService extends IService<CampusIdentityVerification> {
    /** 查询当前用户的校园身份认证状态。
     * @return 本人提交的四项资料和审核状态
     */
    CampusIdentityVO currentStatus();

    /** 提交校园身份人工审核申请。
     * @param request 明文保存的学号、姓名、学校和校区
     * @return 当前申请状态
     */
    CampusIdentityVO submitManualApplication(SubmitManualCampusVerificationRequest request);

    /** 查询待审核的校园身份申请。
     * @return 含四项申请资料的待审核列表
     */
    List<CampusIdentityReviewVO> pendingReviews();

    /** 审核校园身份申请并记录审计。
     * @param id 申请编号
     * @param approve 是否通过
     * @param request 审核意见
     * @param operatorId 管理员编号
     * @return 更新后的审核结果
     */
    CampusIdentityReviewVO review(long id, boolean approve, ReviewDecisionRequest request, long operatorId);
}
