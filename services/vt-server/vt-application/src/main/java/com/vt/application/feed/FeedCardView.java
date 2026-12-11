package com.vt.application.feed;

import com.vt.domain.feed.FeedTag;

import java.util.List;

/**
 * 推荐卡片视图。playUrl/coverUrl 由服务层出页时现签，不是快照的一部分。
 */
public record FeedCardView(String videoPublicId, String playUrl, String coverUrl, Long durationMs,
                           FeedAuthorView author, List<FeedTag> tags, String reasonKey,
                           List<String> reasonParams, String likeLevel, boolean liked, long commentCount,
                           String recommendToken) {
}
