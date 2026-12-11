package com.vt.application.interaction;

import com.vt.application.feed.FeedAuthorView;

import java.time.Instant;
import java.util.List;

/**
 * 评论视图：一级评论内嵌前 2 条回复，中文文案由前端拼。
 */
public record CommentView(String publicId, FeedAuthorView author, String content, Instant createdAt,
                          String parentPublicId, List<CommentView> replies, int replyCount) {
}
