package com.vt.infrastructure.crypto;

import com.vt.application.port.PhoneCipher;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * 手机号双列保护：HMAC-SHA256 用于登录查找，AES-256-GCM 用于可逆存储。
 * 密钥缺失或长度不是 32 字节时启动直接失败，不允许「没有就跳过加密」。
 */
@Component
public class AesGcmPhoneCipher implements PhoneCipher {

    private static final int IV_LENGTH = 12;
    private static final int TAG_BITS = 128;

    private final byte[] hmacKey;
    private final SecretKeySpec aesKey;
    private final SecureRandom random = new SecureRandom();

    public AesGcmPhoneCipher(@Value("${app.crypto.phone-hmac-key}") String hmacBase64,
                             @Value("${app.crypto.phone-aes-key}") String aesBase64) {
        this.hmacKey = decodeKey(hmacBase64, "PHONE_HMAC_KEY");
        this.aesKey = new SecretKeySpec(decodeKey(aesBase64, "PHONE_AES_KEY"), "AES");
    }

    @Override
    public String hash(String phone) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(hmacKey, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(phone.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("HmacSHA256 不可用", ex);
        }
    }

    @Override
    public String encrypt(String phone) {
        try {
            byte[] iv = new byte[IV_LENGTH];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, aesKey, new GCMParameterSpec(TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(phone.getBytes(StandardCharsets.UTF_8));
            byte[] combined = new byte[iv.length + encrypted.length];
            System.arraycopy(iv, 0, combined, 0, iv.length);
            System.arraycopy(encrypted, 0, combined, iv.length, encrypted.length);
            return Base64.getEncoder().encodeToString(combined);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("手机号加密失败", ex);
        }
    }

    @Override
    public String decrypt(String cipherText) {
        try {
            byte[] combined = Base64.getDecoder().decode(cipherText);
            byte[] iv = new byte[IV_LENGTH];
            byte[] encrypted = new byte[combined.length - IV_LENGTH];
            System.arraycopy(combined, 0, iv, 0, IV_LENGTH);
            System.arraycopy(combined, IV_LENGTH, encrypted, 0, encrypted.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, aesKey, new GCMParameterSpec(TAG_BITS, iv));
            return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException ex) {
            throw new IllegalStateException("手机号解密失败", ex);
        }
    }

    private byte[] decodeKey(String base64, String name) {
        if (base64 == null || base64.isBlank()) {
            throw new IllegalStateException(name + " 未配置，启动终止");
        }
        byte[] key;
        try {
            key = Base64.getDecoder().decode(base64);
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException(name + " 不是合法 base64", ex);
        }
        if (key.length != 32) {
            throw new IllegalStateException(name + " 必须是 32 字节（256 位）");
        }
        return key;
    }
}
