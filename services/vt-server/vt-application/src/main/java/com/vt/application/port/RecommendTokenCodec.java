package com.vt.application.port;

import java.time.Instant;

/**
 * 推荐令牌编解码端口：无状态 HMAC 签名，不落库；迭代 4 聊天入口直接复用。
 */
public interface RecommendTokenCodec {

    String issue(String viewerPublicId, String targetPublicId, String videoPublicId);

    /** 过期、被篡改或不属于当前观看者，一律抛 RECOMMEND_TOKEN_INVALID（对外 7001）。 */
    Payload verify(String token, String viewerPublicId);

    record Payload(String viewerPublicId, String targetPublicId, String videoPublicId, Instant expiresAt) {
    }
}
