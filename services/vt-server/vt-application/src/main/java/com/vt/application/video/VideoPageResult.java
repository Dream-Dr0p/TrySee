package com.vt.application.video;

import java.time.Instant;
import java.util.List;

/**
 * 游标分页结果：nextCreatedAt/nextId 交给 web 层编码成 HMAC 游标。
 */
public record VideoPageResult(List<VideoSummaryView> items, boolean hasMore,
                              Instant nextCreatedAt, Long nextId) {
}
