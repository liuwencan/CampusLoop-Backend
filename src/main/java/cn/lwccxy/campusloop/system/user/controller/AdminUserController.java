package cn.lwccxy.campusloop.system.user.controller;

import cn.lwccxy.campusloop.common.response.*;
import cn.lwccxy.campusloop.system.user.domain.dto.*;
import cn.lwccxy.campusloop.system.user.domain.vo.*;
import cn.lwccxy.campusloop.system.user.service.AdminUserService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/users")
public class AdminUserController {
    private final AdminUserService service;

    @GetMapping
    public PageResponse<AdminUserVO> page(@ModelAttribute UserQuery query) {
        return service.page(query);
    }

    @GetMapping("/{id}")
    public Response<AdminUserDetailVO> detail(@PathVariable long id) {
        return Response.success(service.detail(id));
    }

    @PutMapping("/{id}/status")
    public Response<Void> status(
            @PathVariable long id, @Valid @RequestBody UserStatusRequest request) {
        service.changeStatus(id, request.accountStatus(), request.reason());
        return Response.success();
    }
}
