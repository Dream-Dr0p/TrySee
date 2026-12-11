package com.vt.application.port;

import java.time.Instant;
import java.util.Map;
import java.util.Set;

/**
 * 推荐曝光端口：24 小时去重与作者日频控都依赖「已返回集合」。
 */
public interface FeedExposureRepository {

    Set<Long> exposedVideoIds(long viewerId, Instant since);

    Map<Long, Integer> authorExposureCounts(long viewerId, Instant since);

    void record(long viewerId, long videoId, long authorId, String sessionId);
}
