package com.vt.infrastructure.persistence.po;

import java.time.LocalDateTime;

/**
 * 四路召回的扁平行。标签单独批量查，避免一行多标签导致结果集膨胀。
 */
public class FeedCandidateRow {

    private Long videoId;
    private String videoPublicId;
    private Long authorId;
    private String authorPublicId;
    private String authorNickname;
    private String authorAvatarSha256;
    private String playKey;
    private String coverKey;
    private Integer durationMs;
    private LocalDateTime publishedAt;
    private LocalDateTime authorCreatedAt;
    private Long likeCount;
    private Long commentCount;

    public Long getVideoId() {
        return videoId;
    }

    public void setVideoId(Long videoId) {
        this.videoId = videoId;
    }

    public String getVideoPublicId() {
        return videoPublicId;
    }

    public void setVideoPublicId(String videoPublicId) {
        this.videoPublicId = videoPublicId;
    }

    public Long getAuthorId() {
        return authorId;
    }

    public void setAuthorId(Long authorId) {
        this.authorId = authorId;
    }

    public String getAuthorPublicId() {
        return authorPublicId;
    }

    public void setAuthorPublicId(String authorPublicId) {
        this.authorPublicId = authorPublicId;
    }

    public String getAuthorNickname() {
        return authorNickname;
    }

    public void setAuthorNickname(String authorNickname) {
        this.authorNickname = authorNickname;
    }

    public String getAuthorAvatarSha256() {
        return authorAvatarSha256;
    }

    public void setAuthorAvatarSha256(String authorAvatarSha256) {
        this.authorAvatarSha256 = authorAvatarSha256;
    }

    public String getPlayKey() {
        return playKey;
    }

    public void setPlayKey(String playKey) {
        this.playKey = playKey;
    }

    public String getCoverKey() {
        return coverKey;
    }

    public void setCoverKey(String coverKey) {
        this.coverKey = coverKey;
    }

    public Integer getDurationMs() {
        return durationMs;
    }

    public void setDurationMs(Integer durationMs) {
        this.durationMs = durationMs;
    }

    public LocalDateTime getPublishedAt() {
        return publishedAt;
    }

    public void setPublishedAt(LocalDateTime publishedAt) {
        this.publishedAt = publishedAt;
    }

    public LocalDateTime getAuthorCreatedAt() {
        return authorCreatedAt;
    }

    public void setAuthorCreatedAt(LocalDateTime authorCreatedAt) {
        this.authorCreatedAt = authorCreatedAt;
    }

    public Long getLikeCount() {
        return likeCount;
    }

    public void setLikeCount(Long likeCount) {
        this.likeCount = likeCount;
    }

    public Long getCommentCount() {
        return commentCount;
    }

    public void setCommentCount(Long commentCount) {
        this.commentCount = commentCount;
    }
}
