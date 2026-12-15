package cn.lwccxy.campusloop.business.identity.controller;

import cn.lwccxy.campusloop.business.identity.domain.dto.SubmitRealIdentityRequest;
import cn.lwccxy.campusloop.business.identity.domain.vo.RealIdentityVO;
import cn.lwccxy.campusloop.business.identity.service.RealIdentityService;
import cn.lwccxy.campusloop.common.response.Response;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
/** RealIdentityController：HTTP 接口控制器。 */
@RequestMapping("/api/business/identity/real")
@RestController
public class RealIdentityController {
    private final RealIdentityService identityService;

    public RealIdentityController(RealIdentityService identityService) {
        this.identityService = identityService;
    }
    /** 加密保存提交的实名认证资料并创建审核申请。 */

    @PostMapping
    public Response<RealIdentityVO> submit(@Valid @RequestBody SubmitRealIdentityRequest request) {
        return Response.success(identityService.submit(request));
    }
    /** 查询当前用户的认证状态。 */

    @GetMapping
    public Response<RealIdentityVO> status() {
        return Response.success(identityService.currentStatus());
    }
}
