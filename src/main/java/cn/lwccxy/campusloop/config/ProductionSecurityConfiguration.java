package cn.lwccxy.campusloop.config;

import jakarta.annotation.PostConstruct;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.util.StringUtils;

/** 生产环境拒绝使用缺失或明显的示例安全凭据。 */
@Configuration
@Profile("prod")
public class ProductionSecurityConfiguration {

    private final String[] valuesAndNames;

    public ProductionSecurityConfiguration(Environment environment) {
        this.valuesAndNames = new String[]{
                environment.getProperty("spring.datasource.username", ""), "spring.datasource.username",
                environment.getProperty("spring.datasource.password", ""), "spring.datasource.password",
                environment.getProperty("spring.data.redis.password", ""), "spring.data.redis.password",
                environment.getProperty("minio.accessKey", ""), "minio.accessKey",
                environment.getProperty("minio.secretKey", ""), "minio.secretKey",
                environment.getProperty("sa-token.jwt-secret-key", ""), "sa-token.jwt-secret-key",
                environment.getProperty("campusloop.identity.encryption-key", ""), "campusloop.identity.encryption-key"
        };
    }

    @PostConstruct
    void validateProductionSecrets() {
        validate(valuesAndNames);
    }

    static void validate(String... valuesAndNames) {
        if (valuesAndNames.length % 2 != 0) {
            throw new IllegalArgumentException("Security configuration validation requires name/value pairs");
        }
        for (int index = 0; index < valuesAndNames.length; index += 2) {
            String value = valuesAndNames[index];
            String name = valuesAndNames[index + 1];
            if (!StringUtils.hasText(value) || isExampleValue(value)) {
                throw new IllegalStateException("Missing production security configuration: " + name);
            }
        }
    }

    private static boolean isExampleValue(String value) {
        String normalized = value.trim().toLowerCase(java.util.Locale.ROOT);
        return normalized.contains("changeme")
                || normalized.contains("example")
                || normalized.contains("qaz112233")
                || normalized.equals("123456")
                || normalized.equals("password");
    }
}
