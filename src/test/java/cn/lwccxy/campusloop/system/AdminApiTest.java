package cn.lwccxy.campusloop.system;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import cn.dev33.satoken.exception.NotRoleException;
import cn.dev33.satoken.stp.StpUtil;
import cn.lwccxy.campusloop.common.security.ApiRateLimitInterceptor;
import cn.lwccxy.campusloop.config.GlobalExceptionHandler;
import cn.lwccxy.campusloop.config.SaTokenWebMvcConfiguration;
import cn.lwccxy.campusloop.system.dashboard.controller.AdminDashboardController;
import cn.lwccxy.campusloop.system.dashboard.service.AdminDashboardService;
import cn.lwccxy.campusloop.system.item.controller.AdminItemController;
import cn.lwccxy.campusloop.system.item.service.AdminItemService;
import cn.lwccxy.campusloop.system.order.controller.AdminOrderController;
import cn.lwccxy.campusloop.system.order.service.AdminOrderService;
import cn.lwccxy.campusloop.system.report.controller.*;
import cn.lwccxy.campusloop.system.report.service.ReportService;
import cn.lwccxy.campusloop.system.user.controller.AdminUserController;
import cn.lwccxy.campusloop.system.user.service.AdminUserService;

import org.junit.jupiter.api.*;
import org.mockito.MockedStatic;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;

import java.time.LocalDate;

class AdminApiTest {
    AdminUserService users;
    AdminItemService items;
    AdminOrderService orders;
    AdminDashboardService dashboard;
    ReportService reports;
    MockMvc mvc;

    @BeforeEach
    void setup() {
        users = mock(AdminUserService.class);
        items = mock(AdminItemService.class);
        orders = mock(AdminOrderService.class);
        dashboard = mock(AdminDashboardService.class);
        reports = mock(ReportService.class);
        mvc =
                MockMvcBuilders.standaloneSetup(
                                new AdminUserController(users),
                                new AdminItemController(items),
                                new AdminOrderController(orders),
                                new AdminDashboardController(dashboard),
                                new AdminReportController(reports),
                                new ReportSubmissionController(reports))
                        .setControllerAdvice(new GlobalExceptionHandler())
                        .build();
    }

    @Test
    void bindsFiltersAndDates() throws Exception {
        mvc.perform(
                        get("/api/admin/users")
                                .param("keyword", "user2")
                                .param("role", "USER")
                                .param("pageSize", "5")
                                .param("startDate", "2026-12-01"))
                .andExpect(status().isOk());
        verify(users)
                .page(
                        argThat(
                                q ->
                                        "USER".equals(q.getRole())
                                                && q.getPageSize() == 5
                                                && LocalDate.of(2026, 12, 1)
                                                        .equals(q.getStartDate())));
        mvc.perform(
                        get("/api/admin/dashboard/trade-statistics")
                                .param("startDate", "2026-12-01")
                                .param("endDate", "2026-12-11"))
                .andExpect(status().isOk());
        verify(dashboard).statistics(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 11));
    }

    @Test
    void rejectsInvalidMutationBodiesBeforeCallingServices() throws Exception {
        mvc.perform(
                        put("/api/admin/users/2/status")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"accountStatus\":\"BANNED\",\"reason\":\"旧状态\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(
                        put("/api/admin/users/2/status")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"accountStatus\":\"ROOT\",\"reason\":\"x\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(
                        post("/api/admin/items/10/force-off-shelf")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"reason\":\" \"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(
                        post("/api/admin/reports/1/handle")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"status\":\"PENDING\",\"reason\":\"x\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(
                        post("/api/business/reports")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"targetType\":\"ITEM\",\"targetId\":-1,\"reason\":\"x\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(users, items, reports);
    }

    @Test
    void forwardsValidMutationsAndScopesPersonalQueries() throws Exception {
        var handled =
                new cn.lwccxy.campusloop.system.report.domain.vo.ReportVO(
                        7L, 3L, "ITEM", 10L, "违规商品", "RESOLVED", "核实完成", null, null, null);
        when(reports.handle(eq(7L), any())).thenReturn(handled);
        mvc.perform(
                        post("/api/admin/reports/7/handle")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"status\":\"RESOLVED\",\"reason\":\"核实完成\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RESOLVED"))
                .andExpect(jsonPath("$.data.handleReason").value("核实完成"))
                .andExpect(jsonPath("$.data.evidence").doesNotExist())
                .andExpect(jsonPath("$.data.handleAction").doesNotExist())
                .andExpect(jsonPath("$.data.handledBy").doesNotExist());
        verify(reports)
                .handle(
                        7L,
                        new cn.lwccxy.campusloop.system.report.domain.dto.ReportHandleRequest(
                                "RESOLVED", "核实完成"));
        mvc.perform(
                        post("/api/business/reports")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"targetType\":\"ITEM\",\"targetId\":10,\"reason\":\"违规商品\"}"))
                .andExpect(status().isOk());
        verify(reports)
                .create(
                        new cn.lwccxy.campusloop.system.report.domain.dto.ReportCreateRequest(
                                "ITEM", 10L, "违规商品"));
        mvc.perform(
                        put("/api/admin/users/2/status")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"accountStatus\":\"ACTIVE\",\"reason\":\"恢复\"}"))
                .andExpect(status().isOk());
        verify(users).changeStatus(2, "ACTIVE", "恢复");
        mvc.perform(get("/api/business/reports").param("reporterId", "99"))
                .andExpect(status().isOk());
        verify(reports).page(any(), eq(true));
        mvc.perform(get("/api/business/reports/7")).andExpect(status().isOk());
        verify(reports).detail(7, true);
        mvc.perform(get("/api/admin/orders/9")).andExpect(status().isOk());
        verify(orders).detail(9);
    }

    @Test
    void allAdminRoutesPassThroughExistingRoleGuard() throws Exception {
        var oldContext = cn.dev33.satoken.SaManager.getSaTokenContext();
        cn.dev33.satoken.SaManager.setSaTokenContext(
                new cn.dev33.satoken.spring.SaTokenContextForSpringInJakartaServlet());
        // 使用生产配置中的真实SaInterceptor，非独立测试重复实现权限规则。
        var registry =
                new InterceptorRegistry() {
                    @Override
                    public org.springframework.web.servlet.config.annotation.InterceptorRegistration
                            addInterceptor(
                                    org.springframework.web.servlet.HandlerInterceptor
                                            interceptor) {
                        if (interceptor instanceof cn.dev33.satoken.interceptor.SaInterceptor) {
                            mvc =
                                    MockMvcBuilders.standaloneSetup(
                                                    new AdminUserController(users),
                                                    new AdminItemController(items),
                                                    new AdminOrderController(orders),
                                                    new AdminDashboardController(dashboard),
                                                    new AdminReportController(reports))
                                            .addInterceptors(interceptor)
                                            .setControllerAdvice(new GlobalExceptionHandler())
                                            .build();
                        }
                        return super.addInterceptor(interceptor);
                    }
                };
        new SaTokenWebMvcConfiguration(mock(ApiRateLimitInterceptor.class))
                .addInterceptors(registry);
        try (MockedStatic<StpUtil> auth = mockStatic(StpUtil.class)) {
            auth.when(() -> StpUtil.checkRoleOr("ADMIN", "SUPER_ADMIN"))
                    .thenThrow(new NotRoleException("ADMIN"));
            for (String route :
                    new String[] {
                        "/api/admin/users",
                        "/api/admin/items",
                        "/api/admin/orders",
                        "/api/admin/dashboard",
                        "/api/admin/reports"
                    }) mvc.perform(get(route)).andExpect(status().isForbidden());
            verifyNoInteractions(users, items, orders, dashboard, reports);
        } finally {
            cn.dev33.satoken.SaManager.setSaTokenContext(oldContext);
        }
    }
}
