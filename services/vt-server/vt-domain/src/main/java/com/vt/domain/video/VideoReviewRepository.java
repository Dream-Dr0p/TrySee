package com.vt.domain.video;

/**
 * 审核记录仓储端口。只追加，不更新不删除。
 */
public interface VideoReviewRepository {

    VideoReview create(VideoReview review);
}
