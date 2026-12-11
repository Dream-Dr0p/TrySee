package com.vt.domain.interaction;

import java.util.List;
import java.util.Set;

/**
 * 用户行为事件仓储端口。不感兴趣为永久过滤，曝光依赖推荐曝光表另行统计。
 */
public interface BehaviorEventRepository {

    void record(long userId, long videoId, BehaviorAction action, String reasonCode);

    /** 是否存在任意行为，冷启动判定用。 */
    boolean hasAnyBehavior(long userId);

    /** 该用户标记过不感兴趣的视频内部 id。 */
    Set<Long> notInterestedVideoIds(long userId);

    List<Long> findVideosByAction(long userId, BehaviorAction action, int limit);
}
