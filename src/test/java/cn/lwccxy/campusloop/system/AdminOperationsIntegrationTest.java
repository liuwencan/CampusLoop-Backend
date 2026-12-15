package cn.lwccxy.campusloop.system;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import cn.dev33.satoken.stp.StpUtil;
import cn.lwccxy.campusloop.common.exception.BizException;
import cn.lwccxy.campusloop.common.security.*;
import cn.lwccxy.campusloop.config.MybatisPlusConfiguration;
import cn.lwccxy.campusloop.system.admin.mapper.AdminAuditLogMapper;
import cn.lwccxy.campusloop.system.admin.service.AuditLogService;
import cn.lwccxy.campusloop.system.admin.service.impl.AuditLogServiceImpl;
import cn.lwccxy.campusloop.system.dashboard.service.AdminDashboardService;
import cn.lwccxy.campusloop.system.item.domain.dto.AdminItemQuery;
import cn.lwccxy.campusloop.system.item.service.AdminItemService;
import cn.lwccxy.campusloop.system.order.domain.dto.AdminOrderQuery;
import cn.lwccxy.campusloop.system.order.service.AdminOrderService;
import cn.lwccxy.campusloop.system.report.domain.dto.*;
import cn.lwccxy.campusloop.system.report.service.ReportService;
import cn.lwccxy.campusloop.system.user.domain.dto.UserQuery;
import cn.lwccxy.campusloop.system.user.service.AdminUserService;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;

import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.*;
import org.mockito.MockedStatic;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.transaction.*;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.concurrent.*;

import javax.sql.DataSource;

/** 使用真实Mapper和事务测试管理端，不依赖本机MySQL、Redis或支付渠道。 */
@SpringJUnitConfig(AdminOperationsIntegrationTest.Config.class)
class AdminOperationsIntegrationTest {
    @TestConfiguration
    @EnableTransactionManagement
    @MapperScan({
        "cn.lwccxy.campusloop.business.identity.mapper",
        "cn.lwccxy.campusloop.business.category.mapper",
        "cn.lwccxy.campusloop.business.item.mapper",
        "cn.lwccxy.campusloop.business.trade.mapper",
        "cn.lwccxy.campusloop.system.admin.mapper",
        "cn.lwccxy.campusloop.system.item.mapper",
        "cn.lwccxy.campusloop.system.report.mapper"
    })
    @Import({
        MybatisPlusConfiguration.class,
        AdminUserService.class,
        AdminItemService.class,
        AdminOrderService.class,
        AdminDashboardService.class,
        ReportService.class
    })
    static class Config {
        @Bean
        DataSource dataSource() {
            var source =
                    new DriverManagerDataSource(
                            "jdbc:h2:mem:admin;MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "");
            new ResourceDatabasePopulator(
                            new ClassPathResource("system/admin-schema.sql"),
                            new ClassPathResource("system/report-schema.sql"))
                    .execute(source);
            return source;
        }

        @Bean
        SqlSessionFactory sqlSessionFactory(DataSource source, MybatisPlusInterceptor plugin)
                throws Exception {
            var factory = new MybatisSqlSessionFactoryBean();
            factory.setDataSource(source);
            factory.setPlugins(plugin);
            var config = new MybatisConfiguration();
            config.setMapUnderscoreToCamelCase(true);
            factory.setConfiguration(config);
            return factory.getObject();
        }

        @Bean
        PlatformTransactionManager transactionManager(DataSource source) {
            return new DataSourceTransactionManager(source);
        }

        @Bean
        JdbcTemplate jdbcTemplate(DataSource source) {
            return new JdbcTemplate(source);
        }

        @Bean
        CurrentUserContext current() {
            return mock(CurrentUserContext.class);
        }

        @Bean
        SessionManager sessions() {
            return mock(SessionManager.class);
        }

        @Bean
        AuditLogService audit(AdminAuditLogMapper mapper) {
            return spy(new AuditLogServiceImpl(mapper));
        }
    }

    @Autowired JdbcTemplate jdbc;
    @Autowired AdminUserService users;
    @Autowired AdminItemService items;
    @Autowired AdminOrderService orders;
    @Autowired AdminDashboardService dashboard;
    @Autowired ReportService reports;
    @Autowired CurrentUserContext current;
    @Autowired SessionManager sessions;
    @Autowired AuditLogService audit;
    private MockedStatic<StpUtil> auth;

    @Test
    void concurrentSubmissionsDeduplicateAndConcurrentHandlersOnlyProcessOnce() throws Exception {
        when(current.requireUserId()).thenReturn(3L);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var start = new CountDownLatch(1);
            Callable<Boolean> submit =
                    () -> {
                        assertTrue(start.await(5, TimeUnit.SECONDS));
                        try {
                            reports.create(new ReportCreateRequest("ITEM", 10L, "重复并发举报"));
                            return true;
                        } catch (BizException ex) {
                            assertEquals("RESOURCE_CONFLICT", ex.getErrorCode());
                            return false;
                        }
                    };
            var first = pool.submit(submit);
            var second = pool.submit(submit);
            start.countDown();
            assertNotEquals(first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS));
            long id = reports.page(new ReportQuery(), true).getData().getFirst().id();
            assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM user_report", Integer.class));
            when(current.requireUserId()).thenReturn(1L);
            var handleStart = new CountDownLatch(1);
            Callable<Boolean> handle =
                    () -> {
                        try (var workerAuth = mockStatic(StpUtil.class)) {
                            assertTrue(handleStart.await(5, TimeUnit.SECONDS));
                            try {
                                reports.handle(id, new ReportHandleRequest("RESOLVED", "核实完成"));
                                return true;
                            } catch (BizException ex) {
                                assertEquals("RESOURCE_CONFLICT", ex.getErrorCode());
                                return false;
                            }
                        }
                    };
            var h1 = pool.submit(handle);
            var h2 = pool.submit(handle);
            handleStart.countDown();
            assertNotEquals(h1.get(10, TimeUnit.SECONDS), h2.get(10, TimeUnit.SECONDS));
            assertEquals(
                    1, jdbc.queryForObject("SELECT COUNT(*) FROM admin_audit_log", Integer.class));
        }
    }

    @BeforeEach
    void seed() {
        auth = mockStatic(StpUtil.class);
        reset(current, sessions, audit);
        when(current.requireUserId()).thenReturn(1L);
        for (String table :
                new String[] {
                    "user_report",
                    "admin_audit_log",
                    "item_snapshot",
                    "trade_order",
                    "item_image",
                    "trade_item",
                    "item_category",
                    "campus_identity_verification",
                    "user_identity_verification",
                    "sys_user"
                }) jdbc.update("DELETE FROM " + table);
        for (int id = 1; id <= 5; id++)
            jdbc.update(
                    "INSERT INTO"
                        + " sys_user(id,username,nickname,phone,role,account_status,password_hash)"
                        + " VALUES (?,?,?,?,?,'ACTIVE','secretHash')",
                    id,
                    "user" + id,
                    "昵称" + id,
                    "1380000000" + id,
                    id == 1 || id == 5 ? "ADMIN" : id == 4 ? "SUPER_ADMIN" : "USER");
        jdbc.update("INSERT INTO item_category(id,name,enabled) VALUES (1,'数码设备',1),(2,'教材教辅',0)");
        jdbc.update(
                "INSERT INTO trade_item(id,seller_id,category_id,title,description,price,status)"
                    + " VALUES"
                    + " (10,2,1,'电脑','描述',100,'ON_SALE'),(11,3,2,'课本','描述',20,'PENDING_REVIEW'),(12,2,1,'手机','描述',200,'SOLD')");
        jdbc.update(
                "INSERT INTO item_image(id,item_id,url,sort_order,upload_verified) VALUES"
                        + " (1,10,'https://example.com/item.png',0,1)");
    }

    @AfterEach
    void close() {
        auth.close();
    }

    @Test
    void adminItemsReturnCurrentCategoryNamesIncludingDisabledCategories() throws Exception {
        var result = items.page(new AdminItemQuery());
        assertEquals(3, result.getTotalCount());
        for (var item : result.getData()) {
            assertEquals(item.categoryId() == 1L ? "数码设备" : "教材教辅", item.categoryName());
        }
        assertEquals("教材教辅", items.detail(11).categoryName());
        jdbc.update("UPDATE item_category SET name='电子数码' WHERE id=1");
        assertEquals("电子数码", items.detail(10).categoryName());
        var mvc =
                org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup(
                                new cn.lwccxy.campusloop.system.item.controller.AdminItemController(
                                        items))
                        .build();
        mvc.perform(
                        org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                                        "/api/admin/items")
                                .param("categoryId", "1"))
                .andExpect(
                        org.springframework.test.web.servlet.result.MockMvcResultMatchers.status()
                                .isOk())
                .andExpect(
                        org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath(
                                        "$.data[0].categoryId")
                                .value(1))
                .andExpect(
                        org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath(
                                        "$.data[0].categoryName")
                                .value("电子数码"));
        jdbc.update("DELETE FROM item_category WHERE id=1");
        assertNull(items.detail(10).categoryName());
        assertEquals(3, items.page(new AdminItemQuery()).getTotalCount());
        var empty = new AdminItemQuery();
        empty.setCategoryId(999L);
        assertTrue(items.page(empty).getData().isEmpty());
    }

    @Test
    void filtersPaginatesAndOmitsCredentials() throws Exception {
        UserQuery q = new UserQuery();
        q.setRole("USER");
        q.setKeyword("1380000000");
        q.setPageSize(1);
        var page = users.page(q);
        assertEquals(2, page.getTotalCount());
        assertEquals(1, page.getData().size());
        String json =
                new com.fasterxml.jackson.databind.ObjectMapper()
                        .findAndRegisterModules()
                        .writeValueAsString(page);
        assertFalse(json.contains("passwordHash"));
        assertFalse(json.contains("secretHash"));
        assertEquals(2, users.detail(2).itemCount());
        q.setStartDate(LocalDate.of(2026, 12, 12));
        q.setEndDate(LocalDate.of(2026, 12, 11));
        assertThrows(BizException.class, () -> users.page(q));
        assertThrows(BizException.class, () -> users.detail(999));
        var itemQuery = new AdminItemQuery();
        itemQuery.setStatus("PENDING_REVIEW");
        assertEquals(11, items.page(itemQuery).getData().getFirst().id());
        assertEquals(1, items.detail(10).imageUrls().size());
        assertEquals("SOLD", items.detail(12).status());
    }

    @Test
    void statusChangesProtectAdminsRevokeSessionsAndAudit() {
        jdbc.update(
                "INSERT INTO sys_user(id,username,role,account_status) VALUES"
                        + " (6,'assistant','AI','ACTIVE')");
        assertThrows(BizException.class, () -> users.changeStatus(6, "DISABLED", "原因"));
        assertThrows(BizException.class, () -> users.changeStatus(1, "DISABLED", "原因"));
        assertThrows(BizException.class, () -> users.changeStatus(4, "DISABLED", "原因"));
        assertThrows(BizException.class, () -> users.changeStatus(5, "DISABLED", "原因"));
        users.changeStatus(2, "DISABLED", "暂停使用");
        assertEquals("DISABLED", users.detail(2).user().accountStatus());
        verify(sessions).logoutUser(2);
        UserQuery disabled = new UserQuery();
        disabled.setAccountStatus("DISABLED");
        assertEquals(1, users.page(disabled).getTotalCount());
        assertEquals(
                1,
                dashboard
                        .overview(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 2))
                        .disabledUsers());
        users.changeStatus(2, "ACTIVE", "恢复使用");
        assertEquals("ACTIVE", users.detail(2).user().accountStatus());
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM admin_audit_log", Integer.class));
        assertEquals(
                2, jdbc.queryForObject("SELECT version FROM sys_user WHERE id=2", Integer.class));
    }

    @Test
    void rejectsRemovedStatusAndKeepsLegacyBanAsDisableAlias() {
        assertEquals(
                "INVALID_ARGUMENT",
                assertThrows(BizException.class, () -> users.changeStatus(2, "BANNED", "原因"))
                        .getErrorCode());
        UserQuery query = new UserQuery();
        query.setAccountStatus("BANNED");
        assertThrows(BizException.class, () -> users.page(query));
        var legacy =
                new cn.lwccxy.campusloop.system.admin.service.impl.AdminAccountServiceImpl(
                        null, current, audit, users);
        legacy.ban(2, "旧接口停用");
        assertEquals("DISABLED", users.detail(2).user().accountStatus());
        verify(sessions).logoutUser(2);
    }

    @Test
    void migratesLegacyBannedUsersWithoutEnablingThem() {
        jdbc.update("UPDATE sys_user SET account_status='BANNED',version=7 WHERE id=2");
        jdbc.update("UPDATE sys_user SET account_status='DISABLED',version=3 WHERE id=3");
        new ResourceDatabasePopulator(
                        new ClassPathResource("db/migration/V18__unify_account_status.sql"))
                .execute(java.util.Objects.requireNonNull(jdbc.getDataSource()));
        assertEquals("DISABLED", users.detail(2).user().accountStatus());
        assertEquals(
                8, jdbc.queryForObject("SELECT version FROM sys_user WHERE id=2", Integer.class));
        assertEquals("DISABLED", users.detail(3).user().accountStatus());
        assertEquals(
                3, jdbc.queryForObject("SELECT version FROM sys_user WHERE id=3", Integer.class));
        assertEquals("ACTIVE", users.detail(1).user().accountStatus());
        assertEquals(
                0,
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM sys_user WHERE account_status='BANNED'",
                        Integer.class));
    }

    private void addOrder(
            long id,
            String orderStatus,
            String paymentStatus,
            String refundStatus,
            String created,
            String paid,
            String completed,
            String refunded) {
        jdbc.update(
                "INSERT INTO"
                    + " trade_order(id,order_no,item_id,item_title,item_description,item_image_urls,item_price,buyer_id,seller_id,order_amount,order_status,payment_status,refund_status,created_at,paid_at,completed_at,refunded_at)"
                    + " VALUES (?,?,10,'订单电脑','原始描述','[]',100,3,2,100,?,?,?,?,?,?,?)",
                id,
                "ORDER" + id,
                orderStatus,
                paymentStatus,
                refundStatus,
                created,
                paid,
                completed,
                refunded);
    }

    @Test
    void occupiedItemsCannotBeRemovedAndOrderDetailIncludesSnapshot() {
        addOrder(
                20,
                "WAITING_HANDOVER",
                "PAID",
                "NONE",
                "2026-12-01 10:00:00",
                "2026-12-02 11:00:00",
                null,
                null);
        assertThrows(BizException.class, () -> items.forceOffShelf(10, "违规商品"));
        jdbc.update(
                "INSERT INTO"
                    + " item_snapshot(id,order_id,title,description,price,category_name,condition_level,image_urls)"
                    + " VALUES (1,20,'原始标题','原始描述',100,'数码','九成新','[]')");
        assertEquals("原始标题", orders.detail(20).order().getSnapshot().getTitle());
        var q = new AdminOrderQuery();
        q.setSellerId(2L);
        q.setPaymentStatus("PAID");
        q.setKeyword("ORDER20");
        assertEquals(1, orders.page(q).getTotalCount());
        q.setBuyerId(999L);
        assertEquals(0, orders.page(q).getTotalCount());
        jdbc.update("UPDATE trade_order SET order_status='CLOSED' WHERE id=20");
        items.forceOffShelf(10, "违规商品");
        assertEquals("OFF_SHELF", items.detail(10).status());
        assertThrows(BizException.class, () -> items.forceOffShelf(12, "违规商品"));
        assertThrows(BizException.class, () -> items.forceOffShelf(11, "违规商品"));
    }

    @Test
    void statisticsUseEventDatesRefundAmountsAndFillMissingDays() {
        addOrder(
                20,
                "COMPLETED",
                "PAID",
                "NONE",
                "2026-12-01 10:00:00",
                "2026-12-02 11:00:00",
                "2026-12-03 12:00:00",
                null);
        addOrder(
                21,
                "CLOSED",
                "PAID",
                "SUCCESS",
                "2026-12-01 10:00:00",
                "2026-12-02 11:00:00",
                null,
                "2026-12-04 13:00:00");
        var stats = dashboard.statistics(LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 5));
        assertEquals(0, stats.createdOrders());
        assertEquals(2, stats.paidOrders());
        assertEquals(1, stats.completedOrders());
        assertEquals(1, stats.refundedOrders());
        assertEquals(0, new BigDecimal("100").compareTo(stats.netPaidAmount()));
        assertEquals(4, stats.days().size());
        assertEquals(0, stats.days().get(3).paidAmount().compareTo(BigDecimal.ZERO));
        var overview = dashboard.overview(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 5));
        assertEquals(5, overview.totalUsers());
        assertEquals(2, overview.totalOrders());
        assertEquals(5, overview.dailyTrades().size());
        assertEquals(0, new BigDecimal("200").compareTo(overview.totalPaidAmount()));
        assertThrows(
                BizException.class,
                () -> dashboard.statistics(LocalDate.of(2025, 1, 1), LocalDate.of(2026, 12, 1)));
    }

    @Test
    void reportsDeduplicateEnforceOwnershipAndHandleOnce() {
        when(current.requireUserId()).thenReturn(3L);
        var report = reports.create(new ReportCreateRequest("ITEM", 10L, "违规"));
        assertThrows(
                BizException.class,
                () -> reports.create(new ReportCreateRequest("ITEM", 10L, "再次举报")));
        assertEquals(1, reports.page(new ReportQuery(), true).getTotalCount());
        when(current.requireUserId()).thenReturn(2L);
        assertThrows(BizException.class, () -> reports.detail(report.id(), true));
        when(current.requireUserId()).thenReturn(1L);
        var handled = reports.handle(report.id(), new ReportHandleRequest("RESOLVED", "确认违规"));
        assertEquals("RESOLVED", handled.status());
        assertEquals("ON_SALE", items.detail(10).status());
        assertThrows(
                BizException.class,
                () -> reports.handle(report.id(), new ReportHandleRequest("REJECTED", "重复处理")));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM admin_audit_log", Integer.class));
        assertEquals(
                1L, jdbc.queryForObject("SELECT operator_id FROM admin_audit_log", Long.class));
    }

    @Test
    void rollbackPreservesPendingReportAndSessions() {
        when(current.requireUserId()).thenReturn(3L);
        var report = reports.create(new ReportCreateRequest("USER", 2L, "骚扰"));
        when(current.requireUserId()).thenReturn(1L);
        doThrow(new IllegalStateException("audit unavailable"))
                .when(audit)
                .record(
                        eq(1L),
                        eq("REPORT"),
                        eq(report.id()),
                        anyString(),
                        anyString(),
                        anyString());
        assertThrows(
                IllegalStateException.class,
                () -> reports.handle(report.id(), new ReportHandleRequest("RESOLVED", "确认骚扰")));
        assertEquals("ACTIVE", users.detail(2).user().accountStatus());
        assertEquals("PENDING", reports.detail(report.id(), false).status());
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM admin_audit_log", Integer.class));
        verifyNoInteractions(sessions);
    }

    @Test
    void rejectsUnauthorizedOrderReportsAndInvalidStatuses() {
        addOrder(20, "PENDING_PAYMENT", "UNPAID", "NONE", "2026-12-01 10:00:00", null, null, null);
        assertThrows(
                BizException.class,
                () -> reports.create(new ReportCreateRequest("ORDER", 20L, "问题")));
        when(current.requireUserId()).thenReturn(3L);
        var report = reports.create(new ReportCreateRequest("ORDER", 20L, "订单问题"));
        when(current.requireUserId()).thenReturn(1L);
        assertThrows(
                BizException.class,
                () -> reports.handle(report.id(), new ReportHandleRequest("PENDING", "处理")));
        assertThrows(
                BizException.class,
                () -> reports.handle(report.id(), new ReportHandleRequest(null, "处理")));
        assertEquals(
                "REJECTED",
                reports.handle(report.id(), new ReportHandleRequest("REJECTED", "未发现违规")).status());
    }
}
