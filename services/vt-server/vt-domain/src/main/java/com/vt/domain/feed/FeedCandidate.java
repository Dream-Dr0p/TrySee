package com.vt.domain.feed;

import java.time.Instant;
import java.util.List;

/**
 * 推荐候选的完整快照。字段全部来自召回查询，不含任何签名 URL。
 */
public record FeedCandidate(String videoPublicId, long videoId, long authorId, String authorPublicId,
                            String authorNickname, String authorAvatarVersion, String playKey, String coverKey,
                            Long durationMs, List<FeedTag> tags, Instant publishedAt, boolean authorNew,
                            long likeCount, long commentCount) {
}
