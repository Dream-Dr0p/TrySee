package com.vt.domain.video;

import java.time.Instant;

/**
 * 视频审核记录（单管理员签批）。每次通过/拒绝/下架都留一条。
 */
public final class VideoReview {

    private final long id;
    private final long videoId;
    private final long reviewerAdminId;
    private final Action action;
    private final String reasonCode;
    private final String reasonText;
    private final VideoStatus beforeStatus;
    private final VideoStatus afterStatus;
    private final Instant createdAt;

    private VideoReview(long id, long videoId, long reviewerAdminId, Action action, String reasonCode,
                        String reasonText, VideoStatus beforeStatus, VideoStatus afterStatus,
                        Instant createdAt) {
        this.id = id;
        this.videoId = videoId;
        this.reviewerAdminId = reviewerAdminId;
        this.action = action;
        this.reasonCode = reasonCode;
        this.reasonText = reasonText;
        this.beforeStatus = beforeStatus;
        this.afterStatus = afterStatus;
        this.createdAt = createdAt;
    }

    public static VideoReview create(long videoId, long reviewerAdminId, Action action, String reasonCode,
                                     String reasonText, VideoStatus beforeStatus, VideoStatus afterStatus) {
        return new VideoReview(0L, videoId, reviewerAdminId, action, reasonCode, reasonText,
                beforeStatus, afterStatus, Instant.EPOCH);
    }

    public static VideoReview restore(long id, long videoId, long reviewerAdminId, Action action,
                                      String reasonCode, String reasonText, VideoStatus beforeStatus,
                                      VideoStatus afterStatus, Instant createdAt) {
        return new VideoReview(id, videoId, reviewerAdminId, action, reasonCode, reasonText,
                beforeStatus, afterStatus, createdAt);
    }

    public long id() {
        return id;
    }

    public long videoId() {
        return videoId;
    }

    public long reviewerAdminId() {
        return reviewerAdminId;
    }

    public Action action() {
        return action;
    }

    public String reasonCode() {
        return reasonCode;
    }

    public String reasonText() {
        return reasonText;
    }

    public VideoStatus beforeStatus() {
        return beforeStatus;
    }

    public VideoStatus afterStatus() {
        return afterStatus;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public enum Action {
        APPROVE,
        REJECT,
        OFFLINE
    }
}
