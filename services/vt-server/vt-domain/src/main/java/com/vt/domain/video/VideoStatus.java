package com.vt.domain.video;

/**
 * 视频状态机取值。流转规则只在 {@link Video} 内实现。
 */
public enum VideoStatus {
    UPLOADING,
    TRANSCODING,
    PENDING_REVIEW,
    PUBLISHED,
    APPROVED,
    REJECTED,
    OFFLINE,
    TRANSCODE_FAILED,
    FAILED_PERMANENT,
    DELETED
}
