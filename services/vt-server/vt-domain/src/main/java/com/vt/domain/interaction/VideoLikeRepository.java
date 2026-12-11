package com.vt.domain.interaction;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 点赞仓储端口。唯一键（user_id, video_id）兜底幂等。
 */
public interface VideoLikeRepository {

    /** 幂等点赞；并发插入冲突视为成功。 */
    void like(long userId, long videoId);

    /** 幂等取消。 */
    void unlike(long userId, long videoId);

    boolean liked(long userId, long videoId);

    long countByVideo(long videoId);

    Map<Long, Long> countByVideoIds(List<Long> videoIds);

    Set<Long> likedVideoIds(long userId, List<Long> videoIds);
}
