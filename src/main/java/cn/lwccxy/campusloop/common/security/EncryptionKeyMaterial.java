package cn.lwccxy.campusloop.common.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** 从 YML 配置统一加载数据密钥，不向业务代码暴露密钥内容。 */
@Component
public class EncryptionKeyMaterial {
    private final byte[] key;

    public EncryptionKeyMaterial(@Value("${campusloop.identity.encryption-key}") String configuredKey) {
        if (configuredKey == null || configuredKey.isBlank()) {
            throw new IllegalArgumentException("campusloop.identity.encryption-key must not be blank");
        }
        try {
            // 沿用原先的派生方式，兼容已有 AES 密文及 HMAC 摘要。
            this.key = MessageDigest.getInstance("SHA-256")
                    .digest(configuredKey.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    byte[] keyBytes() {
        return key.clone();
    }
}
