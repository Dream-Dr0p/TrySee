package com.vt.application.interaction;

import java.time.Instant;
import java.util.List;

/**
 * 评论分页结果。nextCreatedAt/nextId 供接口层编成 HMAC 游标。
 */
public record CommentPageView(List<CommentView> items, boolean hasMore, Instant nextCreatedAt, Long nextId) {
}
