package cn.lwccxy.campusloop.config;

import cn.lwccxy.campusloop.business.identity.domain.entity.SysUser;
import cn.lwccxy.campusloop.business.identity.mapper.SysUserMapper;
import cn.lwccxy.campusloop.common.exception.BizException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;

/** 仅在显式开启时使用环境变量创建一次受保护的管理员种子账号。 */
@Configuration
@Profile("!test")
@ConditionalOnProperty(prefix = "campusloop.admin.seed", name = "enabled", havingValue = "true")
public class AdminSeedConfiguration {
    /** 在显式启用时创建缺失的管理员种子账号。 */
    @Bean
    public AdminSeedRunner adminSeedRunner(Environment environment, SysUserMapper userMapper,
                                           PasswordEncoder passwordEncoder) {
        return new AdminSeedRunner(environment, userMapper, passwordEncoder);
    }

    public static final class AdminSeedRunner implements org.springframework.boot.CommandLineRunner {
        private final Environment environment;
        private final SysUserMapper userMapper;
        private final PasswordEncoder passwordEncoder;

        public AdminSeedRunner(Environment environment, SysUserMapper userMapper, PasswordEncoder passwordEncoder) {
            this.environment = environment;
            this.userMapper = userMapper;
            this.passwordEncoder = passwordEncoder;
        }
    /** 该方法执行当前组件声明的业务职责。 */

        @Override
        public void run(String... args) {
            String username = required("CAMPUSLOOP_ADMIN_SEED_USERNAME", "campusloop.admin.seed.username");
            String password = required("CAMPUSLOOP_ADMIN_SEED_PASSWORD", "campusloop.admin.seed.password");
            String role = environment.getProperty("CAMPUSLOOP_ADMIN_SEED_ROLE",
                    environment.getProperty("campusloop.admin.seed.role", "SUPER_ADMIN"));
            if (!"ADMIN".equals(role) && !"SUPER_ADMIN".equals(role)) {
                throw new IllegalStateException("管理员种子角色必须为 ADMIN 或 SUPER_ADMIN");
            }
            if (userMapper.selectOne(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysUser>()
                    .eq(SysUser::getUsername, username)) != null) return;
            SysUser user = new SysUser();
            user.setUsername(username.trim());
            user.setPasswordHash(passwordEncoder.encode(password));
            user.setNickname("平台管理员");
            user.setRole(role);
            user.setAccountStatus("ACTIVE");
            userMapper.insert(user);
        }

        private String required(String envKey, String propertyKey) {
            String value = environment.getProperty(envKey, environment.getProperty(propertyKey, ""));
            if (value == null || value.isBlank()) throw new IllegalStateException("缺少管理员种子配置: " + envKey);
            return value;
        }
    }
}
