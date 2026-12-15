package cn.lwccxy.campusloop.ai;

import cn.lwccxy.campusloop.ai.controller.AiConversationController;
import cn.lwccxy.campusloop.ai.enums.MessageRole;
import cn.lwccxy.campusloop.ai.service.AiConversationService;
import cn.lwccxy.campusloop.ai.service.ChatAgentPipeline;
import cn.lwccxy.campusloop.business.identity.domain.entity.SysUser;
import cn.lwccxy.campusloop.business.identity.mapper.SysUserMapper;
import cn.lwccxy.campusloop.common.exception.BizException;
import cn.lwccxy.campusloop.common.security.CurrentUserContext;
import cn.lwccxy.campusloop.config.GlobalExceptionHandler;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import javax.sql.DataSource;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringJUnitConfig(AiConversationDeletionTest.Config.class)
class AiConversationDeletionTest {
    @Configuration
    @EnableTransactionManagement
    @MapperScan("cn.lwccxy.campusloop.ai.mapper")
    @Import(AiConversationService.class)
    static class Config {
        @Bean
        DataSource dataSource() {
            return new DriverManagerDataSource(
                    "jdbc:h2:mem:ai-deletion;MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "");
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
        @Bean ObjectMapper objectMapper() { return new ObjectMapper(); }
        @Bean SysUserMapper users() {
            SysUserMapper users = mock(SysUserMapper.class);
            SysUser user = new SysUser();
            user.setId(1L);
            user.setRole("USER");
            user.setAccountStatus("ACTIVE");
            when(users.selectById(1L)).thenReturn(user);
            return users;
        }
    }

    @Autowired AiConversationService conversations;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void seed() {
        jdbc.execute("DROP ALL OBJECTS");
        jdbc.execute("CREATE TABLE ai_conversation (id BIGINT PRIMARY KEY, user_id BIGINT, "
                + "title VARCHAR(200), message_count INT, create_time TIMESTAMP, update_time TIMESTAMP)");
        jdbc.execute("CREATE TABLE ai_message (id BIGINT AUTO_INCREMENT PRIMARY KEY, conversation_id BIGINT, "
                + "user_id BIGINT, role VARCHAR(16), content TEXT, created_by BIGINT, create_time TIMESTAMP)");
        jdbc.update("INSERT INTO ai_conversation (id, user_id) VALUES (10, 1), (11, 1), (20, 2)");
        for (String role : new String[]{"USER", "ASSISTANT", "TOOL"}) {
            jdbc.update("INSERT INTO ai_message (conversation_id, user_id, role, content) VALUES (10, 1, ?, 'test')", role);
        }
        jdbc.update("INSERT INTO ai_message (conversation_id, user_id, role) VALUES (11, 1, 'USER'), (20, 2, 'USER')");
    }

    @Test
    void deletesEveryMessageRoleAndPreservesOtherConversations() {
        conversations.delete(1L, 10L);
        assertEquals(0, count("ai_conversation", "id", 10));
        assertEquals(0, count("ai_message", "conversation_id", 10));
        assertEquals(1, count("ai_conversation", "id", 11));
        assertEquals(1, count("ai_message", "conversation_id", 11));
        assertEquals(1, count("ai_conversation", "id", 20));
        assertEquals(1, count("ai_message", "conversation_id", 20));
    }

    @Test
    void rejectsMissingAndOtherUsersConversations() {
        for (long id : new long[]{20, 999}) {
            BizException failure = assertThrows(BizException.class, () -> conversations.delete(1L, id));
            assertEquals("AI_CONVERSATION_NOT_FOUND", failure.getErrorCode());
        }
        assertEquals(1, count("ai_conversation", "id", 20));
        assertEquals(1, count("ai_message", "conversation_id", 20));
    }

    @Test
    void deletesEmptyConversation() {
        jdbc.update("INSERT INTO ai_conversation (id, user_id) VALUES (12, 1)");
        conversations.delete(1L, 12L);
        assertEquals(0, count("ai_conversation", "id", 12));
    }

    @Test
    void rollsBackMessageDeletionWhenConversationDeletionFails() {
        jdbc.execute("CREATE TABLE deletion_guard (conversation_id BIGINT REFERENCES ai_conversation(id))");
        jdbc.update("INSERT INTO deletion_guard VALUES (10)");
        assertThrows(DataIntegrityViolationException.class, () -> conversations.delete(1L, 10L));
        assertEquals(1, count("ai_conversation", "id", 10));
        assertEquals(3, count("ai_message", "conversation_id", 10));
    }

    @Test
    void rejectsLateRepliesAfterDeletion() {
        conversations.delete(1L, 10L);
        BizException failure = assertThrows(BizException.class,
                () -> conversations.append(1L, 10L, MessageRole.ASSISTANT, "late reply"));
        assertEquals("AI_CONVERSATION_NOT_FOUND", failure.getErrorCode());
        assertEquals(0, count("ai_message", "conversation_id", 10));
    }

    @Test
    void exposesDeleteEndpointUsingAuthenticatedUser() throws Exception {
        CurrentUserContext user = mock(CurrentUserContext.class);
        when(user.requireUserId()).thenReturn(1L);
        var mvc = MockMvcBuilders.standaloneSetup(
                        new AiConversationController(conversations, mock(ChatAgentPipeline.class), user))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
        mvc.perform(delete("/api/ai/conversations/10"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
        assertEquals(0, count("ai_message", "conversation_id", 10));
        mvc.perform(delete("/api/ai/conversations/20"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("AI_CONVERSATION_NOT_FOUND"));
        verify(user, times(2)).requireUserId();
    }

    private int count(String table, String column, long id) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE " + column + " = ?", Integer.class, id);
    }
}
