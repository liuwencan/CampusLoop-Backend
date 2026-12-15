package cn.lwccxy.campusloop.system.admin.controller;

import cn.lwccxy.campusloop.business.identity.domain.dto.ReviewDecisionRequest;
import cn.lwccxy.campusloop.business.identity.domain.vo.CampusIdentityReviewVO;
import cn.lwccxy.campusloop.business.identity.domain.vo.RealIdentityReviewVO;
import cn.lwccxy.campusloop.business.identity.service.CampusIdentityService;
import cn.lwccxy.campusloop.business.identity.service.RealIdentityService;
import cn.lwccxy.campusloop.common.response.Response;
import cn.lwccxy.campusloop.common.security.CurrentUserContext;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;
/** IdentityReviewController：HTTP 接口控制器。 */
@RequestMapping("/api/admin")
@RestController
public class IdentityReviewController {
    private final CampusIdentityService campusIdentityService;
    private final RealIdentityService realIdentityService;
    private final CurrentUserContext currentUser;

    public IdentityReviewController(CampusIdentityService campusIdentityService,
                                    RealIdentityService realIdentityService,
                                    CurrentUserContext currentUser) {
        this.campusIdentityService = campusIdentityService;
        this.realIdentityService = realIdentityService;
        this.currentUser = currentUser;
    }
    /** 该方法查询并返回当前权限范围内的数据。 */

    @GetMapping("/campus-identity-verifications")
    public Response<List<CampusIdentityReviewVO>> campusQueue() {
        return Response.success(campusIdentityService.pendingReviews());
    }
    /** 该方法执行当前组件声明的业务职责。 */

    @PostMapping("/campus-identity-verifications/{id}/approve")
    public Response<CampusIdentityReviewVO> approveCampus(@PathVariable long id,
                                                            @Valid @RequestBody ReviewDecisionRequest request) {
        return Response.success(campusIdentityService.review(id, true, request, currentUser.requireUserId()));
    }
    /** 该方法执行当前组件声明的业务职责。 */

    @PostMapping("/campus-identity-verifications/{id}/reject")
    public Response<CampusIdentityReviewVO> rejectCampus(@PathVariable long id,
                                                           @Valid @RequestBody ReviewDecisionRequest request) {
        return Response.success(campusIdentityService.review(id, false, request, currentUser.requireUserId()));
    }
    /** 该方法查询并返回当前权限范围内的数据。 */

    @GetMapping("/identity-verifications")
    public Response<List<RealIdentityReviewVO>> realQueue() {
        return Response.success(realIdentityService.pendingReviews());
    }
    /** 该方法执行当前组件声明的业务职责。 */

    @PostMapping("/identity-verifications/{id}/approve")
    public Response<RealIdentityReviewVO> approveReal(@PathVariable long id,
                                                       @Valid @RequestBody ReviewDecisionRequest request) {
        return Response.success(realIdentityService.review(id, true, request, currentUser.requireUserId()));
    }
    /** 该方法执行当前组件声明的业务职责。 */

    @PostMapping("/identity-verifications/{id}/reject")
    public Response<RealIdentityReviewVO> rejectReal(@PathVariable long id,
                                                      @Valid @RequestBody ReviewDecisionRequest request) {
        return Response.success(realIdentityService.review(id, false, request, currentUser.requireUserId()));
    }
}
