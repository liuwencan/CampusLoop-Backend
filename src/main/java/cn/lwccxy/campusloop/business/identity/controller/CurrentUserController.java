package cn.lwccxy.campusloop.business.identity.controller;

import cn.lwccxy.campusloop.business.identity.domain.dto.ChangePasswordRequest;
import cn.lwccxy.campusloop.business.identity.domain.dto.UpdateProfileRequest;
import cn.lwccxy.campusloop.business.identity.domain.vo.UserProfileVO;
import cn.lwccxy.campusloop.business.identity.service.IdentityUserService;
import cn.lwccxy.campusloop.common.response.Response;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
/** CurrentUserController：HTTP 接口控制器。 */
@RequestMapping("/api/business/users/me")
@RestController
public class CurrentUserController {
    private final IdentityUserService userService;

    public CurrentUserController(IdentityUserService userService) {
        this.userService = userService;
    }
    /** 读取当前登录用户的脱敏资料和认证状态。 */

    @GetMapping
    public Response<UserProfileVO> currentProfile() {
        return Response.success(userService.currentProfile());
    }
    /** 更新当前用户允许修改的个人资料字段。 */

    @PatchMapping
    public Response<UserProfileVO> updateProfile(@Valid @RequestBody UpdateProfileRequest request) {
        return Response.success(userService.updateProfile(request));
    }
    /** 校验本人手机号短信验证码后更新密码并注销现有会话。 */

    @PostMapping("/password")
    public Response<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        userService.changePassword(request);
        return Response.success();
    }
}
