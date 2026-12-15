package cn.lwccxy.campusloop.business.file.service;

import io.minio.BucketExistsArgs;
import io.minio.GetObjectArgs;
import io.minio.GetObjectResponse;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.SetBucketPolicyArgs;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.UUID;

@Slf4j
@Service
public class MinioService {

    private static final String DEFAULT_CONTENT_TYPE = "application/octet-stream";

    @Autowired
    private MinioClient minioClient;


    @Value("${minio.bucketName}")
    private String bucketName;

    @Value("${minio.endpoint}")
    private String endpoint;

    private void createBucketIfNotExists(boolean publicRead) throws Exception {
        if (!minioClient.bucketExists(BucketExistsArgs.builder().bucket(bucketName).build())) {
            minioClient.makeBucket(MakeBucketArgs.builder().bucket(bucketName).build());

            if (publicRead) {
                String policy = "{\"Version\":\"2012-10-17\",\"Statement\":[{\"Effect\":\"Allow\",\"Principal\":{\"AWS\":[\"*\"]},\"Action\":[\"s3:GetObject\"],\"Resource\":[\"arn:aws:s3:::" + bucketName + "/*\"]}]}";
                minioClient.setBucketPolicy(
                        SetBucketPolicyArgs.builder()
                                .bucket(bucketName)
                                .config(policy)
                                .build()
                );
            }
        }
    }

    public String uploadFile(MultipartFile file, String bizType) throws Exception {
        createBucketIfNotExists(true);

        String originalFilename = file.getOriginalFilename();
        String objectName = buildObjectName(bizType, originalFilename);
        minioClient.putObject(
                PutObjectArgs.builder()
                        .bucket(bucketName)
                        .object(objectName)
                        .stream(file.getInputStream(), file.getSize(), -1)
                        .contentType(resolveContentType(file.getContentType(), originalFilename))
                        .build()
        );

        return buildFileUrl(objectName);
    }

    public String uploadFile(String objectName, byte[] content, String contentType) throws Exception {
        createBucketIfNotExists(true);
        try (InputStream stream = new ByteArrayInputStream(content)) {
            minioClient.putObject(
                    PutObjectArgs.builder()
                            .bucket(bucketName)
                            .object(objectName)
                            .stream(stream, content.length, -1)
                            .contentType(resolveContentType(contentType, objectName))
                            .build()
            );
            return buildFileUrl(objectName);
        }
    }

    public InputStream downloadFile(String objectName) throws Exception {
        GetObjectResponse response = minioClient.getObject(
                GetObjectArgs.builder()
                        .bucket(bucketName)
                        .object(objectName)
                        .build()
        );
        return response;
    }

    public void deleteFile(String objectName) throws Exception {
        minioClient.removeObject(RemoveObjectArgs.builder()
                .bucket(bucketName)
                .object(objectName)
                .build());
    }

    private String buildObjectName(String bizType, String originalFilename) {
        String normalizedBizType = normalizeBizType(bizType);
        String datePath = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        String randomName = UUID.randomUUID().toString().replace("-", "");
        return String.format("%s/%s/%s%s", normalizedBizType, datePath, randomName, extractSuffix(originalFilename));
    }

    private String normalizeBizType(String bizType) {
        if (bizType == null || bizType.isBlank()) {
            return "common";
        }

        String normalized = bizType.trim().toLowerCase().replaceAll("[^a-z0-9/_-]", "");
        return normalized.isBlank() ? "common" : normalized;
    }

    private String extractSuffix(String originalFilename) {
        if (originalFilename == null || originalFilename.isBlank()) {
            return "";
        }

        int dotIndex = originalFilename.lastIndexOf('.');
        if (dotIndex < 0 || dotIndex == originalFilename.length() - 1) {
            return "";
        }

        return originalFilename.substring(dotIndex);
    }

    private String resolveContentType(String contentType, String filename) {
        if (contentType != null && !contentType.isBlank() && !DEFAULT_CONTENT_TYPE.equalsIgnoreCase(contentType)) {
            return contentType;
        }

        String suffix = extractSuffix(filename).toLowerCase(Locale.ROOT);
        return switch (suffix) {
            case ".jpg", ".jpeg" -> "image/jpeg";
            case ".png" -> "image/png";
            case ".gif" -> "image/gif";
            case ".webp" -> "image/webp";
            case ".bmp" -> "image/bmp";
            case ".mp4" -> "video/mp4";
            case ".mov" -> "video/quicktime";
            case ".m4v" -> "video/x-m4v";
            case ".webm" -> "video/webm";
            case ".ogg", ".ogv" -> "video/ogg";
            case ".avi" -> "video/x-msvideo";
            default -> DEFAULT_CONTENT_TYPE;
        };
    }

    private String buildFileUrl(String objectName) {
        String cleanEndpoint = endpoint.endsWith("/") ? endpoint.substring(0, endpoint.length() - 1) : endpoint;
        return String.format("%s/%s/%s", cleanEndpoint, bucketName, objectName);
    }
}
