package com.vt.domain.video;

import com.vt.domain.common.DomainError;
import com.vt.domain.common.DomainException;

import java.time.Instant;
import java.util.EnumSet;
import java.util.Set;

/**
 * 视频聚合。所有状态流转收敛在这里，controller/service 不得自行判断状态。
 *
 * <p>非法流转一律抛 {@link DomainError#VIDEO_STATE_INVALID}（对外 6001）。</p>
 */
public final class Video {

    private static final int TITLE_MAX = 60;
    private static final int DESC_MAX = 500;

    /** 审核拒绝原因码固定枚举，非法值按参数错误处理（对外 1001）。 */
    private static final Set<String> REJECT_REASON_CODES =
            Set.of("CONTENT_VIOLATION", "PORNOGRAPHY", "VIOLENCE", "COPYRIGHT", "OTHER");

    private static final Set<VideoStatus> DELETABLE_STATUSES = EnumSet.of(
            VideoStatus.UPLOADING, VideoStatus.PENDING_REVIEW, VideoStatus.PUBLISHED,
            VideoStatus.APPROVED, VideoStatus.REJECTED, VideoStatus.OFFLINE);

    private final long id;
    private final String publicId;
    private final long userId;
    private final VideoVisibility visibility;
    private final Instant createdAt;
    private String title;
    private String description;
    private VideoStatus status;
    private String originalKey;
    private String playKey;
    private String coverKey;
    private Long durationMs;
    private Long sizeBytes;
    private String rejectReasonCode;
    private String rejectReasonText;
    private Instant publishedAt;
    private boolean deleted;

    private Video(long id, String publicId, long userId, String title, String description,
                   VideoVisibility visibility, VideoStatus status, String originalKey, String playKey,
                   String coverKey, Long durationMs, Long sizeBytes, String rejectReasonCode,
                   String rejectReasonText, Instant publishedAt, boolean deleted, Instant createdAt) {
        this.id = id;
        this.publicId = publicId;
        this.userId = userId;
        this.title = title;
        this.description = description;
        this.visibility = visibility;
        this.status = status;
        this.originalKey = originalKey;
        this.playKey = playKey;
        this.coverKey = coverKey;
        this.durationMs = durationMs;
        this.sizeBytes = sizeBytes;
        this.rejectReasonCode = rejectReasonCode;
        this.rejectReasonText = rejectReasonText;
        this.publishedAt = publishedAt;
        this.deleted = deleted;
        this.createdAt = createdAt;
    }

    /** 创建即 UPLOADING；原始对象 key 由服务端生成，先给基址，上传凭证时补扩展名。 */
    public static Video create(String publicId, long userId, String title, String description,
                               VideoVisibility visibility, String originalKey) {
        requireText(publicId, "publicId");
        requireText(originalKey, "originalKey");
        validateTitle(title);
        validateDescription(description);
        if (visibility == null) {
            throw new DomainException(DomainError.PARAM_INVALID, "可见性不能为空");
        }
        return new Video(0L, publicId, userId, title.trim(),
                description == null || description.isBlank() ? null : description.trim(),
                visibility, VideoStatus.UPLOADING, originalKey, null, null, null, null, null, null, null,
                false, Instant.EPOCH);
    }

    public static Video restore(long id, String publicId, long userId, String title, String description,
                                VideoVisibility visibility, VideoStatus status, String originalKey,
                                String playKey, String coverKey, Long durationMs, Long sizeBytes,
                                String rejectReasonCode, String rejectReasonText, Instant publishedAt,
                                boolean deleted, Instant createdAt) {
        return new Video(id, publicId, userId, title, description, visibility, status, originalKey,
                playKey, coverKey, durationMs, sizeBytes, rejectReasonCode, rejectReasonText, publishedAt,
                deleted, createdAt);
    }

    /** 申请视频上传凭证时改写原始对象 key（含扩展名），仅 UPLOADING 允许。 */
    public void assignOriginalKey(String originalKey) {
        requireStatus("申请上传凭证", VideoStatus.UPLOADING);
        requireText(originalKey, "originalKey");
        this.originalKey = originalKey;
    }

    /** 申请封面上传凭证时写入封面 key，仅 UPLOADING 允许。 */
    public void assignCoverKey(String coverKey) {
        requireStatus("申请封面上传凭证", VideoStatus.UPLOADING);
        requireText(coverKey, "coverKey");
        this.coverKey = coverKey;
    }

    /** 上传完成：UPLOADING → TRANSCODING。 */
    public void markUploaded(long sizeBytes) {
        requireStatus("完成上传", VideoStatus.UPLOADING);
        if (sizeBytes <= 0) {
            throw new DomainException(DomainError.VIDEO_UPLOAD_INVALID, "上传对象为空");
        }
        this.sizeBytes = sizeBytes;
        this.status = VideoStatus.TRANSCODING;
    }

    /** 转码成功：TRANSCODING → PENDING_REVIEW。 */
    public void markTranscoded(String playKey, String coverKey, long durationMs) {
        requireStatus("转码完成", VideoStatus.TRANSCODING);
        requireText(playKey, "playKey");
        this.playKey = playKey;
        if (coverKey != null && !coverKey.isBlank()) {
            this.coverKey = coverKey;
        }
        this.durationMs = durationMs;
        this.status = VideoStatus.PENDING_REVIEW;
    }

    /**
     * 转码失败：TRANSCODING → TRANSCODE_FAILED（还可重试）或 FAILED_PERMANENT（次数用尽）。
     */
    public void markTranscodeFailed(boolean permanent) {
        requireStatus("转码失败", VideoStatus.TRANSCODING);
        this.status = permanent ? VideoStatus.FAILED_PERMANENT : VideoStatus.TRANSCODE_FAILED;
    }

    /** 重试转码：TRANSCODE_FAILED → TRANSCODING。 */
    public void retryTranscoding() {
        requireStatus("重试转码", VideoStatus.TRANSCODE_FAILED);
        this.status = VideoStatus.TRANSCODING;
    }

    /** 审核通过：PUBLIC → PUBLISHED，PRIVATE → APPROVED；同时记录首次发布时间。 */
    public void approve() {
        requireStatus("审核通过", VideoStatus.PENDING_REVIEW);
        this.status = visibility == VideoVisibility.PUBLIC ? VideoStatus.PUBLISHED : VideoStatus.APPROVED;
        this.rejectReasonCode = null;
        this.rejectReasonText = null;
        if (this.publishedAt == null) {
            this.publishedAt = Instant.now();
        }
    }

    /** 审核拒绝：PENDING_REVIEW → REJECTED，原因码必填且必须是固定枚举。 */
    public void reject(String reasonCode, String reasonText) {
        requireStatus("审核拒绝", VideoStatus.PENDING_REVIEW);
        if (reasonCode == null || !REJECT_REASON_CODES.contains(reasonCode)) {
            throw new DomainException(DomainError.PARAM_INVALID, "拒绝原因码不合法");
        }
        if (reasonText != null && reasonText.trim().length() > 200) {
            throw new DomainException(DomainError.PARAM_INVALID, "拒绝说明不能超过 200 个字符");
        }
        this.rejectReasonCode = reasonCode;
        this.rejectReasonText = reasonText == null || reasonText.isBlank() ? null : reasonText.trim();
        this.status = VideoStatus.REJECTED;
    }

    /** 下架：PUBLISHED / APPROVED → OFFLINE，原因必填。 */
    public void offline(String reasonText) {
        requireStatus("下架", VideoStatus.PUBLISHED, VideoStatus.APPROVED);
        if (reasonText == null || reasonText.isBlank()) {
            throw new DomainException(DomainError.PARAM_INVALID, "下架原因不能为空");
        }
        if (reasonText.trim().length() > 200) {
            throw new DomainException(DomainError.PARAM_INVALID, "下架原因不能超过 200 个字符");
        }
        this.rejectReasonText = reasonText.trim();
        this.status = VideoStatus.OFFLINE;
    }

    /** 作者软删除：只改状态与标记，媒体对象本轮保留。 */
    public void delete() {
        if (!DELETABLE_STATUSES.contains(status)) {
            throw new DomainException(DomainError.VIDEO_STATE_INVALID, "当前状态不允许删除");
        }
        this.status = VideoStatus.DELETED;
        this.deleted = true;
    }

    /**
     * 可播判定唯一出口：公开且审核通过；或私密已通过且观看者是作者。
     */
    public boolean isPlayableBy(long viewerId) {
        if (deleted || playKey == null || playKey.isBlank()) {
            return false;
        }
        if (status == VideoStatus.PUBLISHED) {
            return true;
        }
        return status == VideoStatus.APPROVED
                && visibility == VideoVisibility.PRIVATE
                && userId == viewerId;
    }

    private void requireStatus(String operation, VideoStatus... allowed) {
        for (VideoStatus candidate : allowed) {
            if (status == candidate) {
                return;
            }
        }
        throw new DomainException(DomainError.VIDEO_STATE_INVALID, "当前状态不允许" + operation);
    }

    private static void validateTitle(String title) {
        if (title == null || title.isBlank() || title.trim().length() > TITLE_MAX) {
            throw new DomainException(DomainError.PARAM_INVALID, "标题需为 1–60 个字符");
        }
    }

    private static void validateDescription(String description) {
        if (description != null && description.trim().length() > DESC_MAX) {
            throw new DomainException(DomainError.PARAM_INVALID, "描述不能超过 500 个字符");
        }
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new DomainException(DomainError.PARAM_INVALID, field + " 不能为空");
        }
    }

    public long id() {
        return id;
    }

    public String publicId() {
        return publicId;
    }

    public long userId() {
        return userId;
    }

    public String title() {
        return title;
    }

    public String description() {
        return description;
    }

    public VideoVisibility visibility() {
        return visibility;
    }

    public VideoStatus status() {
        return status;
    }

    public String originalKey() {
        return originalKey;
    }

    public String playKey() {
        return playKey;
    }

    public String coverKey() {
        return coverKey;
    }

    public Long durationMs() {
        return durationMs;
    }

    public Long sizeBytes() {
        return sizeBytes;
    }

    public String rejectReasonCode() {
        return rejectReasonCode;
    }

    public String rejectReasonText() {
        return rejectReasonText;
    }

    public Instant publishedAt() {
        return publishedAt;
    }

    public boolean deleted() {
        return deleted;
    }

    public Instant createdAt() {
        return createdAt;
    }
}
