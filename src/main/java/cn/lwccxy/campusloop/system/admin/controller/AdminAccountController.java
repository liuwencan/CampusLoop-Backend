package cn.lwccxy.campusloop.system.admin.controller;

import cn.lwccxy.campusloop.common.response.Response;
import cn.lwccxy.campusloop.system.admin.domain.dto.AdminRoleUpdateRequest;
import cn.lwccxy.campusloop.system.admin.service.AdminAccountService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
/** AdminAccountController：HTTP 接口控制器。 */
@RequestMapping("/api/admin/users")
@RestController
public class AdminAccountController {
    private final AdminAccountService adminAccountService;

    public AdminAccountController(AdminAccountService adminAccountService) {
        this.adminAccountService = adminAccountService;
    }
    /** 仅允许超级管理员调整角色并记录审计。 */
    @PutMapping("/{id}/role")
    public Response<Void> changeRole(@PathVariable long id, @Valid @RequestBody AdminRoleUpdateRequest request) {
        adminAccountService.changeRole(id, request.getRole());
        return Response.success();
    }
    /** 兼容旧封禁入口，统一停用账号；新调用使用 PUT /{id}/status。 */

    @PostMapping("/{id}/ban")
    public Response<Void> ban(@PathVariable long id, @RequestParam String reason) {
        adminAccountService.ban(id, reason);
        return Response.success();
    }
}
