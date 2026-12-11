package com.vt.domain.interaction;

import com.vt.domain.common.DomainError;
import com.vt.domain.common.DomainException;

import java.time.Instant;

/**
 * 视频评论聚合：一级评论与回复一级共用一套规则。
 *
 * <p>内容 1–500 字；回复必须挂在同一视频的一级评论下；只有作者本人可软删。</p>
 */
public final class VideoComment {

    private static final int CONTENT_MAX = 500;

    private final long id;
    private final String publicId;
    private final long videoId;
    private final long userId;
    private final Long parentId;
    private final Instant createdAt;
    private String content;
    private CommentStatus status;

    private VideoComment(long id, String publicId, long videoId, long userId, Long parentId,
                         String content, CommentStatus status, Instant createdAt) {
        this.id = id;
        this.publicId = publicId;
        this.videoId = videoId;
        this.userId = userId;
        this.parentId = parentId;
        this.content = content;
        this.status = status;
        this.createdAt = createdAt;
    }

    public static VideoComment create(String publicId, long videoId, long userId, Long parentId, String content) {
        if (publicId == null || publicId.isBlank()) {
            throw new DomainException(DomainError.COMMENT_INVALID, "评论标识不能为空");
        }
        return new VideoComment(0L, publicId, videoId, userId, parentId,
                validateContent(content), CommentStatus.NORMAL, Instant.EPOCH);
    }

    public static VideoComment restore(long id, String publicId, long videoId, long userId, Long parentId,
                                       String content, CommentStatus status, Instant createdAt) {
        return new VideoComment(id, publicId, videoId, userId, parentId, content, status, createdAt);
    }

    /** 回复归属校验：父评论必须存在、未删除，且属于同一视频。 */
    public static void requireReplyTarget(VideoComment parent, long videoId) {
        if (parent == null || parent.deleted() || parent.videoId() != videoId) {
            throw new DomainException(DomainError.COMMENT_INVALID, "父评论不属于该视频或已删除");
        }
        if (parent.parentId() != null) {
            throw new DomainException(DomainError.COMMENT_INVALID, "只支持回复一级评论");
        }
    }

    /** 作者软删；非作者一律按不存在处理，避免泄漏评论归属。 */
    public void deleteBy(long requesterId) {
        if (userId != requesterId) {
            throw new DomainException(DomainError.NOT_FOUND);
        }
        this.status = CommentStatus.DELETED;
    }

    public boolean deleted() {
        return status == CommentStatus.DELETED;
    }

    private static String validateContent(String content) {
        if (content == null || content.isBlank()) {
            throw new DomainException(DomainError.COMMENT_INVALID, "评论内容不能为空");
        }
        String trimmed = content.trim();
        if (trimmed.length() > CONTENT_MAX) {
            throw new DomainException(DomainError.COMMENT_INVALID, "评论不能超过 500 个字符");
        }
        return trimmed;
    }

    public long id() {
        return id;
    }

    public String publicId() {
        return publicId;
    }

    public long videoId() {
        return videoId;
    }

    public long userId() {
        return userId;
    }

    public Long parentId() {
        return parentId;
    }

    public String content() {
        return content;
    }

    public CommentStatus status() {
        return status;
    }

    public Instant createdAt() {
        return createdAt;
    }
}
