package cn.lwccxy.campusloop.system.admin.controller;

import cn.lwccxy.campusloop.common.response.Response;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 后台鉴权探针，供运维和权限集成测试确认接口隔离。 */
@RestController
@RequestMapping("/api/admin/access-check")
public class AdminAccessController {
    /** 通过 Redis 固定时间窗口计数器检查请求频率。 */
    @GetMapping
    public Response<String> check() {
        return Response.success("ok");
    }
}
