package cn.lwccxy.campusloop.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
/** SecurityBeansConfiguration：应用配置。 */
@Configuration
public class SecurityBeansConfiguration {
    /** 该方法执行当前组件声明的业务职责。 */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
