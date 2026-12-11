package com.vt.application.port;

import com.vt.application.feed.FeedSnapshotItem;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

/**
 * 推荐快照存储端口。会话过期与游标错误必须区分：前者 410 + 4100。
 */
public interface FeedSnapshotStore {

    void save(long viewerId, String sessionId, List<FeedSnapshotItem> items, Duration ttl);

    Optional<List<FeedSnapshotItem>> load(long viewerId, String sessionId);

    /** 不感兴趣后要删该用户全部会话，只删当前会话会导致换会话又出现。 */
    void deleteByViewer(long viewerId);

    /** 当日 feed 请求次数，冷启动「前 3 次」判定用。 */
    long incrementRequests(long viewerId, Duration ttl);
}
