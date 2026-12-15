package cn.lwccxy.campusloop.business.identity.controller;

import cn.lwccxy.campusloop.business.identity.domain.dto.SubmitManualCampusVerificationRequest;
import cn.lwccxy.campusloop.business.identity.domain.vo.CampusIdentityVO;
import cn.lwccxy.campusloop.business.identity.service.CampusIdentityService;
import cn.lwccxy.campusloop.common.response.Response;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
/** CampusIdentityController：HTTP 接口控制器。 */
@RequestMapping("/api/business/identity/campus")
@RestController
public class CampusIdentityController {
    private final CampusIdentityService identityService;

    public CampusIdentityController(CampusIdentityService identityService) {
        this.identityService = identityService;
    }
    /** 查询当前用户的认证状态。 */

    @GetMapping
    public Response<CampusIdentityVO> status() {
        return Response.success(identityService.currentStatus());
    }
    /** 提交学号、姓名、学校和校区，等待管理员审核。 */

    @PostMapping({"", "/manual"})
    public Response<CampusIdentityVO> submitManual(
            @Valid @RequestBody SubmitManualCampusVerificationRequest request) {
        return Response.success(identityService.submitManualApplication(request));
    }
}
