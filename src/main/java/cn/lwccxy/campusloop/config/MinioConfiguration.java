package cn.lwccxy.campusloop.config;

import io.minio.MinioClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
/** MinioConfiguration：应用配置。 */
@Configuration
public class MinioConfiguration {
    /** 该方法执行当前组件声明的业务职责。 */
    @Bean
    public MinioClient minioClient(
            @Value("${minio.endpoint:http://localhost:9000}") String endpoint,
            @Value("${minio.accessKey:}") String accessKey,
            @Value("${minio.secretKey:}") String secretKey) {
        return MinioClient.builder().endpoint(endpoint).credentials(
                accessKey.isBlank() ? "anonymous" : accessKey,
                secretKey.isBlank() ? "anonymous" : secretKey).build();
    }
}
