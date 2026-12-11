package com.vt.application.feed;

import java.util.List;

/**
 * 推荐流一页。nextCursor 为空表示没有下一页，sessionId 用于前端判断是否需要刷新。
 */
public record FeedPageView(List<FeedCardView> items, String nextCursor, boolean hasMore, String sessionId) {
}
