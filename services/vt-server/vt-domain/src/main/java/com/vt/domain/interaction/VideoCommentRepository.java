package com.vt.domain.interaction;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 评论仓储端口。所有列表查询默认过滤 DELETED。
 */
public interface VideoCommentRepository {

    VideoComment create(VideoComment comment);

    Optional<VideoComment> findByPublicId(String publicId);

    /** 一级评论：parent_id IS NULL，按 created_at, id 倒序。 */
    List<VideoComment> findTopLevelPage(long videoId, Instant afterCreatedAt, Long afterId, int size);

    /** 某条一级评论下的回复，按 created_at, id 升序。 */
    List<VideoComment> findReplies(long parentId, int size);

    int countReplies(long parentId);

    long countByVideo(long videoId);

    /** 批量统计视频评论数（一级 + 回复），供推荐卡片与互动栏使用。 */
    Map<Long, Long> countByVideoIds(List<Long> videoIds);
    void update(VideoComment comment);

    /** 父评论被删除时，回复一并标记 DELETED。 */
    void deleteReplies(long parentId);
}
