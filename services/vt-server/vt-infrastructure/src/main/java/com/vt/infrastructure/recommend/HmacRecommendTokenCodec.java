package com.vt.infrastructure.recommend;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vt.application.port.RecommendTokenCodec;
import com.vt.domain.common.DomainError;
import com.vt.domain.common.DomainException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

/**
 * 无状态推荐令牌：base64url(payload) + "." + base64url(HMAC-SHA256 截断 16 字节)。
 *
 * <p>payload 里观看者只存加盐摘要，不出现手机号或内部主键；令牌 10 分钟有效，不落库。</p>
 */
@Component
public class HmacRecommendTokenCodec implements RecommendTokenCodec {

    private static final String ALGORITHM = "HmacSHA256";
    private static final int MAC_LENGTH = 16;
    private static final int VIEWER_HASH_LENGTH = 16;

    private final byte[] key;
    private final Duration ttl;
    private final ObjectMapper objectMapper;

    public HmacRecommendTokenCodec(@Value("${app.recommend.token-secret}") String secret,
                                   @Value("${app.recommend.token-ttl}") Duration ttl,
                                   ObjectMapper objectMapper) {
        this.key = secret.getBytes(StandardCharsets.UTF_8);
        this.ttl = ttl;
        this.objectMapper = objectMapper;
    }

    @Override
    public String issue(String viewerPublicId, String targetPublicId, String videoPublicId) {
        TokenPayload payload = new TokenPayload(viewerDigest(viewerPublicId), targetPublicId, videoPublicId,
                UUID.randomUUID().toString().replace("-", ""), Instant.now().plus(ttl).getEpochSecond());
        try {
            byte[] json = objectMapper.writeValueAsBytes(payload);
            return Base64.getUrlEncoder().withoutPadding().encodeToString(json)
                    + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(sign(json));
        } catch (Exception ex) {
            throw new IllegalStateException("推荐令牌签发失败", ex);
        }
    }

    @Override
    public Payload verify(String token, String viewerPublicId) {
        if (token == null || token.isBlank()) {
            throw invalid();
        }
        int separator = token.indexOf('.');
        if (separator <= 0 || separator == token.length() - 1) {
            throw invalid();
        }
        try {
            byte[] json = Base64.getUrlDecoder().decode(token.substring(0, separator));
            byte[] mac = Base64.getUrlDecoder().decode(token.substring(separator + 1));
            if (!MessageDigest.isEqual(mac, sign(json))) {
                throw invalid();
            }
            TokenPayload payload = objectMapper.readValue(json, TokenPayload.class);
            if (payload.exp() < Instant.now().getEpochSecond()) {
                throw invalid();
            }
            if (!viewerDigest(viewerPublicId).equals(payload.v())) {
                throw invalid();
            }
            return new Payload(viewerPublicId, payload.t(), payload.w(), Instant.ofEpochSecond(payload.exp()));
        } catch (DomainException ex) {
            throw ex;
        } catch (Exception ex) {
            throw invalid();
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

    private String viewerDigest(String viewerPublicId) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(key, ALGORITHM));
            byte[] digest = mac.doFinal(String.valueOf(viewerPublicId).getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (int i = 0; i < digest.length && hex.length() < VIEWER_HASH_LENGTH; i++) {
                hex.append(String.format("%02x", digest[i]));
            }
            return hex.substring(0, VIEWER_HASH_LENGTH);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("HMAC 不可用", ex);
        }
    }

    private static DomainException invalid() {
        return new DomainException(DomainError.RECOMMEND_TOKEN_INVALID);
    }

    /** 仅含摘要与 publicId，不含手机号、内部主键。 */
    record TokenPayload(String v, String t, String w, String n, long exp) {
    }
}
