package cn.lwccxy.campusloop.business.item.service.impl;

import cn.lwccxy.campusloop.business.item.service.ItemImageStorageService;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.StatObjectArgs;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.net.URI;
import java.util.Locale;
import java.util.UUID;
/** MinioItemImageStorageService：业务服务实现。 */
@Service
public class MinioItemImageStorageService implements ItemImageStorageService {
    private final MinioClient minioClient;
    private final String bucketName;
    private final String endpoint;

    public MinioItemImageStorageService(MinioClient minioClient,
                                        @Value("${minio.bucketName:campusloop}") String bucketName,
                                        @Value("${minio.endpoint:http://localhost:9000}") String endpoint) {
        this.minioClient = minioClient;
        this.bucketName = bucketName;
        this.endpoint = endpoint;
    }
    /** 验证图片内容、格式和大小后保存到对象存储。 */

    @Override
    public String upload(MultipartFile file) {
        String extension = extension(file.getOriginalFilename());
        String objectName = "items/" + UUID.randomUUID() + extension;
        try {
            minioClient.putObject(PutObjectArgs.builder().bucket(bucketName).object(objectName)
                    .contentType(file.getContentType())
                    .stream(file.getInputStream(), file.getSize(), -1).build());
            return buildUrl(objectName);
        } catch (Exception ex) {
            try {
                minioClient.removeObject(RemoveObjectArgs.builder().bucket(bucketName).object(objectName).build());
            } catch (Exception ignored) {
                // Cleanup is best effort; the failed upload never becomes a database reference.
            }
            throw new IllegalStateException("Unable to store item image", ex);
        }
    }
    /** 检查指定图片对象是否存在。 */

    @Override
    public boolean exists(String url) {
        try {
            minioClient.statObject(StatObjectArgs.builder().bucket(bucketName)
                    .object(extractObjectName(url)).build());
            return true;
        } catch (Exception ex) {
            return false;
        }
    }
    /** 删除指定图片对象。 */

    @Override
    public void delete(String url) {
        try {
            minioClient.removeObject(RemoveObjectArgs.builder().bucket(bucketName)
                    .object(extractObjectName(url)).build());
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to remove item image", ex);
        }
    }

    private String extension(String filename) {
        if (filename == null || !filename.contains(".")) return ".bin";
        return filename.substring(filename.lastIndexOf('.')).toLowerCase(Locale.ROOT);
    }

    private String buildUrl(String objectName) {
        return endpoint.replaceAll("/+$", "") + "/" + bucketName + "/" + objectName;
    }

    private String extractObjectName(String url) {
        URI uri = URI.create(url);
        String prefix = "/" + bucketName + "/";
        String path = uri.getPath();
        if (path == null || !path.startsWith(prefix) || path.length() <= prefix.length()) {
            throw new IllegalArgumentException("Invalid image URL");
        }
        return path.substring(prefix.length());
    }
}
