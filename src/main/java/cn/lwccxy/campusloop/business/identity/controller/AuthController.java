package cn.lwccxy.campusloop.business.identity.controller;

import cn.lwccxy.campusloop.business.identity.domain.dto.LoginRequest;
import cn.lwccxy.campusloop.business.identity.domain.dto.RegisterRequest;
import cn.lwccxy.campusloop.business.identity.domain.dto.SendPhoneCodeRequest;
import cn.lwccxy.campusloop.business.identity.domain.vo.LoginVO;
import cn.lwccxy.campusloop.business.identity.service.IdentityUserService;
import cn.lwccxy.campusloop.common.response.Response;
import cn.lwccxy.campusloop.common.sms.VerificationCodeService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
/** AuthController：HTTP 接口控制器。 */
@RequestMapping("/api/business/auth")
@RestController
public class AuthController {
    private final IdentityUserService userService;
    private final VerificationCodeService verificationCodeService;

    public AuthController(IdentityUserService userService, VerificationCodeService verificationCodeService) {
        this.userService = userService;
        this.verificationCodeService = verificationCodeService;
    }

    @PostMapping("/phone-code")
    public Response<?> sendPhoneCode(@Valid @RequestBody SendPhoneCodeRequest request) {
        return verificationCodeService.send(request.getPhone());
    }
    /** 校验注册信息并创建普通用户账号。 */

    @PostMapping("/register")
    public Response<Void> register(@Valid @RequestBody RegisterRequest request) {
        userService.register(request);
        return Response.success();
    }
    /** 验证账号凭据并创建登录会话。 */

    @PostMapping("/login")
    public Response<LoginVO> login(@Valid @RequestBody LoginRequest request) {
        return Response.success(userService.login(request));
    }
    /** 注销当前登录会话。 */

    @PostMapping("/logout")
    public Response<Void> logout() {
        userService.logout();
        return Response.success();
    }
}
