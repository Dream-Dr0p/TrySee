package com.vt.web.common;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Base64;

/**
 * 游标编解码：payload 为 {@code sortKey|id}，附加 8 字节 HMAC 截断签名，防止前端伪造排序键。
 */
@Component
public class CursorCodec {

    private static final String ALGORITHM = "HmacSHA256";
    private static final String SEPARATOR = "|";
    private static final int MAC_LENGTH = 8;

    private final byte[] key;

    public CursorCodec(@Value("${app.jwt.secret}") String secret) {
        this.key = secret.getBytes(StandardCharsets.UTF_8);
    }

    public String encode(String sortKey, String id) {
        byte[] payload = (sortKey + SEPARATOR + id).getBytes(StandardCharsets.UTF_8);
        byte[] mac = sign(payload);
        byte[] combined = new byte[payload.length + mac.length];
        System.arraycopy(payload, 0, combined, 0, payload.length);
        System.arraycopy(mac, 0, combined, payload.length, mac.length);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(combined);
    }

    public Cursor decode(String cursor) {
        try {
            byte[] combined = Base64.getUrlDecoder().decode(cursor);
            if (combined.length <= MAC_LENGTH) {
                throw new BizException(ErrorCode.PARAM_INVALID, "游标格式错误");
            }
            int payloadLength = combined.length - MAC_LENGTH;
            byte[] payload = new byte[payloadLength];
            byte[] mac = new byte[MAC_LENGTH];
            System.arraycopy(combined, 0, payload, 0, payloadLength);
            System.arraycopy(combined, payloadLength, mac, 0, MAC_LENGTH);
            if (!java.security.MessageDigest.isEqual(mac, sign(payload))) {
                throw new BizException(ErrorCode.PARAM_INVALID, "游标签名无效");
            }
            String text = new String(payload, StandardCharsets.UTF_8);
            int index = text.indexOf(SEPARATOR);
            if (index < 0) {
                throw new BizException(ErrorCode.PARAM_INVALID, "游标格式错误");
            }
            return new Cursor(text.substring(0, index), text.substring(index + 1));
        } catch (IllegalArgumentException ex) {
            throw new BizException(ErrorCode.PARAM_INVALID, "游标格式错误");
        }
    }

    private byte[] sign(byte[] payload) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(key, ALGORITHM));
            byte[] full = mac.doFinal(payload);
            byte[] truncated = new byte[MAC_LENGTH];
            System.arraycopy(full, 0, truncated, 0, MAC_LENGTH);
            return truncated;
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("HMAC 不可用", ex);
        }
    }

    public record Cursor(String sortKey, String id) {
    }
}
