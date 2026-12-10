package com.vt.application.video;

import java.time.Instant;

/**
 * 播放凭证。expiresAt 之后前端必须重新拉取，不得缓存超过 TTL。
 */
public record PlayInfoView(String playUrl, Instant expiresAt, Long durationMs, String coverUrl) {
}
