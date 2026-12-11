package com.vt.application.feed;

import com.vt.domain.feed.FeedTag;

import java.util.List;

/**
 * Redis 快照条目：只存出页所需的数据与对象 key，签名 URL 每次出页现签。
 */
public record FeedSnapshotItem(String videoPublicId, long videoId, long authorId, String authorPublicId,
                               String authorNickname, String authorAvatarVersion, String playKey, String coverKey,
                               Long durationMs, List<FeedTag> tags, double score, String reasonKey,
                               List<String> reasonParams) {
}
