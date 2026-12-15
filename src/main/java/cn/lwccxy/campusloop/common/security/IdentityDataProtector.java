package cn.lwccxy.campusloop.common.security;

import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;

/** 身份字段的不可逆唯一性摘要及脱敏；可逆加解密统一使用 EncryptionUtils。 */
@Component
public class IdentityDataProtector {
    private static final String HMAC = "HmacSHA256";
    private final byte[] key;

    public IdentityDataProtector(EncryptionKeyMaterial keyMaterial) {
        this.key = keyMaterial.keyBytes();
    }

    /** 生成归一化身份字段的 HMAC-SHA256 摘要，用于唯一性校验。
     * @param value 待摘要的原文
     * @return 固定长度的摘要字节
     */
    public byte[] hash(String value) {
        try {
            Mac mac = Mac.getInstance(HMAC);
            mac.init(new SecretKeySpec(key, HMAC));
            return mac.doFinal(value.trim().toLowerCase(java.util.Locale.ROOT)
                    .getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Unable to hash identity data", ex);
        }
    }

    /** 脱敏邮箱，仅保留用户名开头少量字符和域名。
     * @param email 原始邮箱
     * @return 脱敏后的邮箱文本
     */
    public String maskEmail(String email) {
        String[] parts = email.split("@", 2);
        if (parts.length != 2) {
            return "***";
        }
        String local = parts[0];
        String visible = local.length() <= 2 ? local.substring(0, 1) : local.substring(0, 2);
        return visible + "***@" + parts[1];
    }

}
