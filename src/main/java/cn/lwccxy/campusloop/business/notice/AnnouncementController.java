package cn.lwccxy.campusloop.business.notice;

import cn.dev33.satoken.stp.StpUtil;
import cn.lwccxy.campusloop.common.exception.BizException;
import cn.lwccxy.campusloop.common.response.Response;
import cn.lwccxy.campusloop.system.admin.service.AuditLogService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/admin/notices")
@RequiredArgsConstructor
public class AnnouncementController {
    private final JdbcTemplate db;
    private final ApplicationEventPublisher events;
    private final AuditLogService audit;

    public record Announcement(@NotNull UUID requestId, @NotBlank @Size(max=80) String title,
            @NotBlank @Size(max=2000) String content, @NotNull Boolean allUsers,
            @Size(max=100) Set<@NotNull @Positive Long> userIds) {}

    @PostMapping("/announcements")
    @Transactional
    public Response<String> publish(@Valid @RequestBody Announcement request) {
        StpUtil.checkRoleOr("ADMIN", "SUPER_ADMIN");
        var ids = request.userIds() == null ? Set.<Long>of() : new TreeSet<>(request.userIds());
        if (request.allUsers() != ids.isEmpty()) throw new BizException("INVALID_ARGUMENT", "请选择全体或指定用户");
        String key = "ANN_" + request.requestId();
        long maxId = request.allUsers() ? db.queryForObject("SELECT COALESCE(MAX(id),0) FROM sys_user", Long.class) : 0;
        for (long id : ids) {
            if (db.queryForObject("SELECT COUNT(*) FROM sys_user WHERE id=? AND role='USER' AND account_status='ACTIVE'",
                    Integer.class, id) == 0) throw new BizException("INVALID_ARGUMENT", "指定用户不存在或不可用");
        }
        events.publishEvent(new NoticeEvents.Announcement(key, request.title().trim(), request.content().trim(),
                Set.copyOf(ids), maxId));
        audit.record(StpUtil.getLoginIdAsLong(), "NOTICE", 0L, "ANNOUNCE", "SUCCESS",
                key + (request.allUsers() ? " 全体用户" : " 人数 " + ids.size()));
        return Response.success(key);
    }
}
