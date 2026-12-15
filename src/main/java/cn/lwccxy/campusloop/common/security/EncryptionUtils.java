package cn.lwccxy.campusloop.common.security;

import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

/** 全项目统一的数据加解密入口；通过构造器注入使用，密钥由 YML 配置。 */
@Component
public class EncryptionUtils {
    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private static final int IV_SIZE = 12;
    private static final int TAG_BITS = 128;

    private final SecretKeySpec key;
    private final SecureRandom random = new SecureRandom();

    public EncryptionUtils(EncryptionKeyMaterial keyMaterial) {
        this.key = new SecretKeySpec(keyMaterial.keyBytes(), "AES");
    }

    /** 加密 UTF-8 文本，返回 Base64 URL 编码的 IV + 密文 + 认证标签；null 原样返回。 */
    public String encrypt(String plaintext) {
        if (plaintext == null) {
            return null;
        }
        try {
            byte[] iv = new byte[IV_SIZE];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            byte[] payload = new byte[IV_SIZE + encrypted.length];
            System.arraycopy(iv, 0, payload, 0, IV_SIZE);
            System.arraycopy(encrypted, 0, payload, IV_SIZE, encrypted.length);
            return Base64.getUrlEncoder().withoutPadding().encodeToString(payload);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Unable to encrypt data", ex);
        }
    }

    /** 解密本工具及原 IdentityDataProtector 生成的密文；格式错误、篡改或密钥不匹配时拒绝解密。 */
    public String decrypt(String ciphertext) {
        if (ciphertext == null) {
            return null;
        }
        try {
            byte[] payload = Base64.getUrlDecoder().decode(ciphertext);
            if (payload.length < IV_SIZE + TAG_BITS / Byte.SIZE) {
                throw new IllegalArgumentException("Invalid encrypted data");
            }
            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, payload, 0, IV_SIZE));
            byte[] decrypted = cipher.doFinal(payload, IV_SIZE, payload.length - IV_SIZE);
            return new String(decrypted, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException ex) {
            throw new IllegalArgumentException("Unable to decrypt data: invalid ciphertext or key", ex);
        }
    }
}
