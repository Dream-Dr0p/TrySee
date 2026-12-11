package com.vt.domain.video;

import com.vt.domain.interest.InterestTag;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * 视频仓储端口。所有查询默认过滤 deleted_at IS NULL，由实现显式保证。
 */
public interface VideoRepository {

    Optional<Video> findByPublicId(String publicId);

    Optional<Video> findByPublicIdAndUserId(String publicId, long userId);

    Optional<Video> findById(long id);

    Video create(Video video);

    void update(Video video);

    /** 我的视频：按 created_at, id 倒序，游标为上一页最后一条。 */
    List<Video> findUserPage(long userId, Instant afterCreatedAt, Long afterId, int size);

    /** 待审队列：PENDING_REVIEW，按 created_at, id 升序（先提交先审）。 */
    List<Video> findReviewQueue(Instant afterCreatedAt, Long afterId, int size);

    void replaceTags(long videoId, List<Long> tagIds);

    List<InterestTag> findTags(long videoId);

    /** 出页前兜底：返回仍然处于 PUBLISHED + PUBLIC 的视频 publicId。 */
    Set<String> findPublishedPublicIds(List<String> publicIds);
}
