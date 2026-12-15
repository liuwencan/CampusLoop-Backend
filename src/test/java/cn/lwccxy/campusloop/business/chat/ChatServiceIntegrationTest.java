package cn.lwccxy.campusloop.business.chat;

import cn.lwccxy.campusloop.business.chat.domain.dto.*;
import cn.lwccxy.campusloop.business.chat.domain.vo.*;
import cn.lwccxy.campusloop.business.chat.service.ChatService;
import cn.lwccxy.campusloop.business.chat.service.impl.ChatServiceImpl;
import cn.lwccxy.campusloop.business.chat.websocket.*;
import cn.lwccxy.campusloop.common.exception.BizException;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.*;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.*;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.transaction.*;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.event.*;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.*;
import cn.lwccxy.campusloop.business.notice.*;
import cn.lwccxy.campusloop.business.item.domain.entity.TradeItem;
import cn.lwccxy.campusloop.business.trade.domain.entity.TradeOrder;
import cn.lwccxy.campusloop.business.trade.mapper.TradeOrderMapper;
import static org.awaitility.Awaitility.await;
import cn.lwccxy.campusloop.system.admin.service.AuditLogService;
import cn.dev33.satoken.stp.StpUtil;
import org.springframework.context.ApplicationEventPublisher;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 独立H2事务集成测试：不启动项目其他模块，不需要Redis/MySQL凭据。 */
@SpringJUnitConfig(ChatServiceIntegrationTest.Config.class)
class ChatServiceIntegrationTest {
    @TestConfiguration
    @EnableTransactionManagement
    @MapperScan({"cn.lwccxy.campusloop.business.chat.mapper",
            "cn.lwccxy.campusloop.business.identity.mapper",
            "cn.lwccxy.campusloop.business.item.mapper"})
    @Import({ChatServiceImpl.class, ChatPushListener.class, NoticeDispatcher.class, NoticeListener.class,
            PaymentReminder.class, AnnouncementController.class})
    static class Config {
        @Bean
        DataSource dataSource() throws Exception {
            DriverManagerDataSource source = new DriverManagerDataSource(
                    "jdbc:h2:mem:chat;MODE=MySQL;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000", "sa", "");
            JdbcTemplate jdbc = new JdbcTemplate(source);
            jdbc.execute("CREATE TABLE sys_user (id BIGINT PRIMARY KEY, username VARCHAR(64), "
                    + "password_hash VARCHAR(255), nickname VARCHAR(64), avatar_url VARCHAR(512), "
                    + "phone VARCHAR(512), role VARCHAR(20), account_status VARCHAR(20), version INT, "
                    + "created_at TIMESTAMP, updated_at TIMESTAMP)");
            jdbc.execute("CREATE TABLE trade_item (id BIGINT PRIMARY KEY, seller_id BIGINT, category_id BIGINT, "
                    + "title VARCHAR(120), description TEXT, price DECIMAL(12,2), condition_level VARCHAR(30), "
                    + "trade_method VARCHAR(20), meetup_location VARCHAR(255), status VARCHAR(20), version INT, "
                    + "created_at TIMESTAMP, updated_at TIMESTAMP)");
            jdbc.execute("CREATE TABLE item_image (id BIGINT PRIMARY KEY, item_id BIGINT, owner_id BIGINT, "
                    + "url VARCHAR(512), media_type VARCHAR(100), file_size BIGINT, sort_order INT, "
                    + "upload_verified INT, created_at TIMESTAMP)");
            String schema = new ClassPathResource("db/migration/V13__chat.sql")
                    .getContentAsString(StandardCharsets.UTF_8)
                    .replace("CHARACTER SET ascii COLLATE ascii_bin", "")
                    .replace("ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci", "");
            for (String statement : schema.split(";")) {
                if (!statement.isBlank()) jdbc.execute(statement);
            }
            // 模拟已扩充字段的现有消息表，测试库使用字符串代替 MySQL JSON。
            jdbc.execute("ALTER TABLE chat_message ADD COLUMN notice_type VARCHAR(64)");
            jdbc.execute("ALTER TABLE chat_message ADD COLUMN extra VARCHAR(16000)");
            String upgrade = java.nio.file.Files.readString(java.nio.file.Path.of("sql/系统通知消息约束.sql"))
                    .replace("\r\n", "\n")
                    .replace("DROP CHECK", "DROP CONSTRAINT")
                    .replace(",\n    DROP", "; ALTER TABLE chat_message DROP")
                    .replace(",\n    ADD", "; ALTER TABLE chat_message ADD");
            for (String statement : upgrade.split(";")) if (!statement.isBlank()) jdbc.execute(statement);
            jdbc.execute("CREATE TABLE trade_order (id BIGINT PRIMARY KEY,buyer_id BIGINT,order_status VARCHAR(30),"
                    + "payment_status VARCHAR(30),close_reason VARCHAR(30),payment_deadline_at TIMESTAMP)");
            return source;
        }
        @Bean
        SqlSessionFactory sqlSessionFactory(DataSource source) throws Exception {
            MybatisSqlSessionFactoryBean factory = new MybatisSqlSessionFactoryBean();
            factory.setDataSource(source);
            MybatisConfiguration configuration = new MybatisConfiguration();
            configuration.setMapUnderscoreToCamelCase(true);
            factory.setConfiguration(configuration);
            return factory.getObject();
        }
        @Bean PlatformTransactionManager transactionManager(DataSource source) {
            return new DataSourceTransactionManager(source);
        }
        @Bean JdbcTemplate jdbcTemplate(DataSource source) { return new JdbcTemplate(source); }
        @Bean AuditLogService audit() { return mock(AuditLogService.class); }
        @Bean TradeOrderMapper orders() { return mock(TradeOrderMapper.class); }
        @Bean Validator validator() { return Validation.buildDefaultValidatorFactory().getValidator(); }
        @Bean ChatSessionRegistry sessions() { return mock(ChatSessionRegistry.class); }
    }

    @Autowired ChatService chat;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager transactionManager;
    @Autowired ChatSessionRegistry sessions;

    @BeforeEach
    void seed() {
        reset(sessions);
        jdbc.update("DELETE FROM trade_order");
        jdbc.update("DELETE FROM chat_message");
        jdbc.update("DELETE FROM chat_conversation");
        jdbc.update("DELETE FROM item_image");
        jdbc.update("DELETE FROM trade_item");
        jdbc.update("DELETE FROM sys_user");
        for (long id = 1; id <= 3; id++) {
            jdbc.update("INSERT INTO sys_user(id, nickname, account_status) VALUES (?, ?, 'ACTIVE')", id, "user" + id);
        }
        jdbc.update("INSERT INTO trade_item(id, seller_id, title, price, status) VALUES (10, 2, '电脑', 100, 'ON_SALE')");
        jdbc.update("INSERT INTO trade_item(id, seller_id, title, price, status) VALUES (11, 2, '自行车', 50, 'ON_SALE')");
        jdbc.update("INSERT INTO trade_item(id, seller_id, title, price, status) VALUES (12, 1, '课本', 10, 'ON_SALE')");
        jdbc.update("INSERT INTO trade_item(id, seller_id, title, price, status) VALUES (13, 3, '其他人商品', 10, 'ON_SALE')");
    }

    @Autowired NoticeListener listener;

    // 在单线程投递器尾部插入屏障，保证断言发生在先前事务的提交回调之后。
    private void awaitDelivery() {
        var worker = (ScheduledExecutorService) org.springframework.test.util.ReflectionTestUtils.getField(listener,"worker");
        assertDoesNotThrow(() -> { worker.submit(() -> {}).get(5,TimeUnit.SECONDS); });
    }

    @Autowired ApplicationEventPublisher events;

    private void system() {
        jdbc.update("UPDATE sys_user SET role='USER'");
        jdbc.update("INSERT INTO sys_user(id,nickname,role,account_status) VALUES(10,'系统通知','SYSTEM','ACTIVE')");
    }

    private void enqueue(Object... batch) {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            for (Object event : batch) events.publishEvent(event);
        });
    }

    @Test
    void previewPrecedesInsertAndCommittedNoticeIsReadOnlyAndDeduplicated() {
        system();
        var event = new NoticeEvents.Identity(1, 77, 1, true, false, "照片模糊");
        when(sessions.hasConnections(1)).thenReturn(true);
        var seen = new CopyOnWriteArrayList<String>();
        doAnswer(invocation -> {
            ChatFrame frame = invocation.getArgument(1);
            ChatMessageVO msg = (ChatMessageVO) frame.data();
            seen.add(frame.type() + "/" + (msg.id() != null) + "/" + jdbc.queryForObject("SELECT COUNT(*) FROM chat_message",Integer.class));
            return null;
        }).when(sessions).broadcast(eq(1L), any());
        enqueue(event, event);
        awaitDelivery();
        assertEquals(List.of("NOTICE_PREVIEW/false/0", "MESSAGE/true/1"), seen);
        var c = chat.conversations(1,1,20).getData().getFirst();
        assertEquals("SYSTEM", c.peer().role());
        assertEquals(1, c.unreadCount());
        var msg = chat.messages(1,c.id(),null,null,20).items().getFirst();
        assertEquals("照片模糊",msg.extra().get("reason"));
        assertEquals("CAMPUS_AUTH_REJECTED", msg.noticeType());
        assertEquals(msg,c.lastMessage());
        assertThrows(BizException.class, () -> chat.send(1,c.id(),text("test","hi")));
        assertThrows(BizException.class, () -> chat.send(1,c.id(),new MessageSendRequest("fake","NOTICE","x",null)));
        assertThrows(BizException.class, () -> chat.requireActiveUser(10));
        assertThrows(BizException.class, () -> chat.messages(2,c.id(),null,null,10));
        reset(sessions);
        assertEquals(1,chat.read(1,c.id(),new MessageReadRequest(msg.id())).updatedCount());
        assertEquals(0,chat.unread(1).unreadCount());
    }

    @Test
    void offlineAndFailedPushPersistButRollbackProducesNothing() {
        system();
        var event = new NoticeEvents.Restored(1,3);
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            events.publishEvent(event);
            status.setRollbackOnly();
        });
        awaitDelivery();
        assertEquals(0,chat.unread(1).unreadCount());
        enqueue(event);
        awaitDelivery();
        verify(sessions,never()).broadcast(anyLong(),any());
        var c = chat.conversations(1,1,20).getData().getFirst();
        when(sessions.hasConnections(1)).thenReturn(true);
        doThrow(new IllegalStateException()).when(sessions).broadcast(eq(1L),any());
        enqueue(new NoticeEvents.Report(1,5,"REJECTED","不成立"));
        awaitDelivery();
        assertEquals(2,chat.unread(1).unreadCount());
        assertEquals("REPORT_RESOLVED",chat.messages(1,c.id(),null,c.lastMessage().id(),20).items().getFirst().noticeType());
    }

    @Test
    void failedInsertRollsBackConversationAndRetrySavesOnce() {
        system();
        jdbc.execute("ALTER TABLE chat_message ADD CONSTRAINT reject_once CHECK (sender_id<>10)");
        try {
            enqueue(new NoticeEvents.Restored(1,9));
            awaitDelivery();
            assertEquals(0,chat.conversations(1,1,20).getTotalCount());
        } finally {
            jdbc.execute("ALTER TABLE chat_message DROP CONSTRAINT reject_once");
        }
        await().atMost(5,TimeUnit.SECONDS).untilAsserted(() -> assertEquals(1,chat.unread(1).unreadCount()));
    }

    @Autowired PaymentReminder reminders;
    @Autowired AnnouncementController announcements;
    @Autowired TradeOrderMapper orders;

    private TradeOrder order() {
        var o = new TradeOrder();
        o.setId(40L); o.setBuyerId(1L); o.setSellerId(2L); o.setOrderNo("CO40"); o.setItemId(10L);
        o.setItemTitle("电脑"); o.setItemPrice(BigDecimal.TEN); o.setOrderAmount(BigDecimal.TEN);
        o.setOrderStatus("WAITING_HANDOVER"); o.setPaymentStatus("PAID"); o.setRefundStatus("NONE");
        when(orders.selectById(40L)).thenReturn(o);
        return o;
    }

    @Test
    void orderNotificationsReachOnlyIntendedParticipants() {
        system();
        var o = order();
        enqueue(new NoticeEvents.Order(o,NoticeType.ORDER_CREATED),new NoticeEvents.Order(o,NoticeType.ORDER_PAID),
                new NoticeEvents.Order(o,NoticeType.ORDER_COMPLETED),new NoticeEvents.Order(o,NoticeType.ORDER_CANCELLED),
                new NoticeEvents.Order(o,NoticeType.ORDER_REFUND_SUCCESS));
        awaitDelivery();
        assertEquals(3,chat.unread(1).unreadCount());
        assertEquals(4,chat.unread(2).unreadCount());
        assertEquals(0,chat.unread(3).unreadCount());
    }

    @Test
    void reminderOnlyOnceAndRechecksPaymentBeforeDelivery() {
        system();
        var o = order();
        var deadline = java.time.LocalDateTime.now(java.time.ZoneId.of("Asia/Shanghai")).plusMinutes(4);
        o.setPaymentDeadlineAt(deadline);
        jdbc.update("INSERT INTO trade_order VALUES(40,1,'PENDING_PAYMENT','UNPAID',NULL,?)",deadline);
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            reminders.scan();
            jdbc.update("UPDATE trade_order SET payment_status='PAID'");
        });
        awaitDelivery();
        assertEquals(0,chat.unread(1).unreadCount());
        jdbc.update("UPDATE trade_order SET payment_status='UNPAID'");
        reminders.scan();
        awaitDelivery();
        reminders.scan();
        awaitDelivery();
        assertEquals(1,chat.unread(1).unreadCount());
        assertEquals(0,chat.unread(2).unreadCount());
    }

    @Test
    void announcementsAreTargetedOrExpandedAndNeverSentToSystem() {
        system();
        try (var auth = mockStatic(StpUtil.class)) {
            var request = new AnnouncementController.Announcement(UUID.randomUUID(),"维护","即将维护",false,Set.of(1L));
            announcements.publish(request);
            announcements.publish(request);
            announcements.publish(new AnnouncementController.Announcement(UUID.randomUUID(),"公告","新功能",true,null));
            assertThrows(BizException.class, () -> announcements.publish(
                    new AnnouncementController.Announcement(UUID.randomUUID(),"公告","新功能",false,Set.of(10L))));
        }
        awaitDelivery();
        assertEquals(2,chat.unread(1).unreadCount());
        assertEquals(1,chat.unread(2).unreadCount());
        assertEquals(1,chat.unread(3).unreadCount());
        assertFalse(chat.conversations(1,1,20).getData().getFirst().lastMessage().extra().containsKey("audienceMaxId"));
    }

    @Test
    void allSixteenCardTypesRoundTripThroughHistory() throws Exception {
        system();
        jdbc.update("INSERT INTO item_image(id,item_id,url,upload_verified,sort_order) VALUES(70,10,'https://example.com/book.png',1,0)");
        var item = new TradeItem();
        item.setId(10L); item.setTitle("二手教材"); item.setSellerId(2L); item.setVersion(8);
        item.setPrice(new BigDecimal("120"));
        enqueue(new NoticeEvents.Review(item,31,false,"请补充封面图片"), new NoticeEvents.Review(item,32,true,null),
                new NoticeEvents.Removed(item,"商品描述需要修改"));
        enqueue(new NoticeEvents.Restored(1,3),
                new NoticeEvents.Report(1,5,"RESOLVED","已处理相关商品"));
        for (boolean campus : List.of(true,false)) {
            enqueue(new NoticeEvents.Identity(1,7,1,campus,false,"请补充认证材料"),
                    new NoticeEvents.Identity(1,7,2,campus,true,null));
        }
        var o = order();
        o.setPaymentDeadlineAt(java.time.LocalDateTime.now(java.time.ZoneId.of("Asia/Shanghai")).plusMinutes(4));
        jdbc.update("INSERT INTO trade_order VALUES(40,1,'PENDING_PAYMENT','UNPAID',NULL,?)",o.getPaymentDeadlineAt());
        for (NoticeType type : NoticeType.values()) {
            if (!type.name().startsWith("ORDER_")) continue;
            enqueue(new NoticeEvents.Order(o,type));
        }
        try (var auth = mockStatic(StpUtil.class)) {
            announcements.publish(new AnnouncementController.Announcement(UUID.randomUUID(),"维护提醒","周日凌晨维护。",false,Set.of(1L)));
        }
        awaitDelivery();
        var examples = new EnumMap<NoticeType, ChatFrame>(NoticeType.class);
        for (long user : List.of(1L,2L)) {
            long conversation = chat.conversations(user,1,20).getData().getFirst().id();
            for (var msg : chat.messages(user,conversation,null,null,100).items()) {
                assertNotNull(msg.extra().get("title"));
                assertEquals("NOTICE",msg.messageType());
                assertEquals(10L,msg.senderId());
                examples.putIfAbsent(NoticeType.valueOf(msg.noticeType()), ChatFrame.of("MESSAGE",msg));
            }
        }
        assertEquals(16, examples.size());
        assertEquals(EnumSet.allOf(NoticeType.class),examples.keySet());
        var json = new com.fasterxml.jackson.databind.ObjectMapper().findAndRegisterModules()
                .disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        json.writerWithDefaultPrettyPrinter().writeValue(new java.io.File("target/notice-cards.json"),examples.values());
    }

    private long open() { return chat.open(1, new ConversationCreateRequest(10L)).conversation().id(); }
    private MessageSendRequest text(String key, String content) {
        return new MessageSendRequest(key, "TEXT", content, null);
    }

    @Test
    void sharesConversationAcrossItemsAndReversedRoles() {
        long id = open();
        assertEquals(id, chat.open(1, new ConversationCreateRequest(11L)).conversation().id());
        assertEquals(id, chat.open(2, new ConversationCreateRequest(12L)).conversation().id());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM chat_conversation", Integer.class));
        assertEquals(0, chat.unread(2).unreadCount());
        assertNull(chat.conversation(1, id).lastMessage());
        assertEquals(1, chat.conversations(2, 1, 20).getTotalCount());
    }

    @Test
    void persistsOfflineDerivesReceiverDeduplicatesAndPublishesOnlyAfterCommit() {
        long id = open();
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        transaction.executeWithoutResult(status -> {
            ChatMessageVO sent = chat.send(1, id, text("retry-1", "还在吗"));
            assertEquals(2L, sent.receiverId());
            assertNull(sent.readAt());
            verifyNoInteractions(sessions);
        });
        verify(sessions).broadcast(eq(1L), argThat(frame -> "MESSAGE".equals(frame.type())));
        verify(sessions).broadcast(eq(2L), argThat(frame -> "MESSAGE".equals(frame.type())));
        ChatMessageVO duplicate = chat.send(1, id, text("retry-1", "还在吗"));
        assertEquals(1, chat.unread(2).unreadCount());
        assertEquals(duplicate.id(), chat.conversation(1, id).lastMessage().id());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM chat_message", Integer.class));
        BizException conflict = assertThrows(BizException.class,
                () -> chat.send(1, id, text("retry-1", "改了内容")));
        assertEquals("RESOURCE_CONFLICT", conflict.getErrorCode());
        verifyNoMoreInteractions(sessions);
    }

    @Test
    void rollbackDoesNotPersistOrPush() {
        long id = open();
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            chat.send(1, id, text("rollback", "应回滚"));
            status.setRollbackOnly();
        });
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM chat_message", Integer.class));
        assertNull(chat.conversation(1, id).lastMessage());
        verifyNoInteractions(sessions);
    }

    @Test
    void readUpdatesOnlyReceivedMessagesUpToBoundaryAndIsIdempotent() {
        long id = open();
        ChatMessageVO first = chat.send(1, id, text("1", "one"));
        ChatMessageVO own = chat.send(2, id, text("2", "reply"));
        ChatMessageVO later = chat.send(1, id, text("3", "later"));
        assertEquals(2, chat.unread(2).unreadCount());
        assertEquals(2, chat.conversation(2, id).unreadCount());
        assertEquals(1, chat.read(2, id, new MessageReadRequest(own.id())).updatedCount());
        assertEquals(0, chat.read(2, id, new MessageReadRequest(own.id())).updatedCount());
        assertEquals(1, chat.unread(2).unreadCount());
        assertEquals(1, chat.unread(1).unreadCount());
        var history = chat.messages(2, id, null, null, 20).items();
        assertNotNull(history.get(0).readAt());
        assertEquals(first.id(), history.get(0).id());
        assertNull(history.get(1).readAt());
        assertEquals(later.id(), history.get(2).id());
        assertNull(history.get(2).readAt());
        verify(sessions).broadcast(eq(1L), argThat(f -> "READ".equals(f.type())));
    }

    @Test
    void supportsOlderHistoryAndReconnectCatchupWithoutMarkingRead() {
        long id = open();
        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < 5; i++) ids.add(chat.send(1, id, text("m" + i, "m" + i)).id());
        MessageCursorVO latest = chat.messages(2, id, null, null, 2);
        assertTrue(latest.hasMore());
        assertEquals(ids.subList(3, 5), latest.items().stream().map(ChatMessageVO::id).toList());
        MessageCursorVO older = chat.messages(2, id, latest.nextCursor(), null, 2);
        assertEquals(ids.subList(1, 3), older.items().stream().map(ChatMessageVO::id).toList());
        MessageCursorVO catchup = chat.messages(2, id, null, ids.get(0), 2);
        assertEquals(ids.subList(1, 3), catchup.items().stream().map(ChatMessageVO::id).toList());
        assertEquals(ids.get(2), catchup.nextCursor());
        assertEquals(5, chat.unread(2).unreadCount());
    }

    @Test
    void enforcesLogicalRelationsAndHidesUnavailableProductDetails() {
        long id = open();
        assertThrows(BizException.class, () -> chat.messages(3, id, null, null, 20));
        assertThrows(BizException.class, () -> chat.send(3, id, text("attack", "not allowed")));
        assertThrows(BizException.class, () -> chat.read(3, id, new MessageReadRequest(1L)));
        assertThrows(BizException.class, () -> chat.open(2, new ConversationCreateRequest(10L)));
        assertThrows(BizException.class, () -> chat.send(1, id, new MessageSendRequest("bad", "ITEM", null, 13L)));
        assertThrows(BizException.class, () -> chat.send(1, id, new MessageSendRequest("bad", "TEXT", "x", 10L)));
        assertThrows(BizException.class, () -> chat.send(1, id, new MessageSendRequest("bad", "IMAGE", "javascript:alert(1)", null)));
        ChatMessageVO card = chat.send(1, id, new MessageSendRequest("card", "ITEM", null, 10L));
        assertEquals(new BigDecimal("100.00"), card.item().price());
        jdbc.update("UPDATE trade_item SET price = 90 WHERE id = 10");
        assertEquals(new BigDecimal("90.00"), chat.messages(1, id, null, null, 20).items().get(0).item().price());
        jdbc.update("DELETE FROM trade_item WHERE id = 10");
        ChatItemVO missing = chat.messages(1, id, null, null, 20).items().get(0).item();
        assertFalse(missing.available());
        assertNull(missing.title());
        jdbc.update("UPDATE sys_user SET account_status = 'DISABLED' WHERE id = 1");
        assertThrows(BizException.class, () -> chat.send(1, id, text("blocked", "blocked")));
    }

    @Test
    void concurrentRetriesCreateOneConversationAndOneMessage() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            List<Callable<Long>> opening = new ArrayList<>();
            for (int i = 0; i < 8; i++) opening.add(this::open);
            Set<Long> conversationIds = new HashSet<>();
            for (Future<Long> result : pool.invokeAll(opening)) conversationIds.add(result.get());
            assertEquals(1, conversationIds.size());
            long id = conversationIds.iterator().next();
            List<Callable<Long>> sending = new ArrayList<>();
            for (int i = 0; i < 8; i++) sending.add(() -> chat.send(1, id, text("same", "same")).id());
            Set<Long> messageIds = new HashSet<>();
            for (Future<Long> result : pool.invokeAll(sending)) messageIds.add(result.get());
            assertEquals(1, messageIds.size());
            assertEquals(1, chat.unread(2).unreadCount());
            assertEquals(messageIds.iterator().next(), chat.conversation(1, id).lastMessage().id());
        } finally {
            pool.shutdownNow();
        }
    }
}
