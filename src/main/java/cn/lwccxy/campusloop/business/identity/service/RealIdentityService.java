package cn.lwccxy.campusloop.business.identity.service;

import com.baomidou.mybatisplus.extension.service.IService;
import cn.lwccxy.campusloop.business.identity.domain.dto.SubmitRealIdentityRequest;
import cn.lwccxy.campusloop.business.identity.domain.entity.UserIdentityVerification;
import cn.lwccxy.campusloop.business.identity.domain.vo.RealIdentityVO;
import cn.lwccxy.campusloop.business.identity.domain.vo.RealIdentityReviewVO;
import cn.lwccxy.campusloop.business.identity.domain.dto.ReviewDecisionRequest;

import java.util.List;
/** RealIdentityService：业务服务接口。 */
public interface RealIdentityService extends IService<UserIdentityVerification> {
    /** 加密保存实名资料并提交管理员审核。
     * @param request 实名信息及材料引用
     * @return 脱敏的认证状态
     */
    RealIdentityVO submit(SubmitRealIdentityRequest request);

    /** 查询当前用户的实名认证状态。
     * @return 脱敏的认证状态
     */
    RealIdentityVO currentStatus();

    /** 查询待审核的实名认证申请。
     * @return 仅包含审核所需脱敏字段的申请列表
     */
    List<RealIdentityReviewVO> pendingReviews();

    /** 审核实名认证申请并记录审计。
     * @param id 申请编号
     * @param approve 是否通过
     * @param request 审核意见
     * @param operatorId 管理员编号
     * @return 脱敏审核结果
     */
    RealIdentityReviewVO review(long id, boolean approve, ReviewDecisionRequest request, long operatorId);
}
