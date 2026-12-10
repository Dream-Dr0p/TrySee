package com.vt.application.video;

import com.vt.application.port.ObjectStorage;
import com.vt.domain.video.Video;
import com.vt.domain.video.VideoStatus;
import com.vt.domain.video.VideoVisibility;

import java.time.Duration;
import java.time.Instant;

/**
 * 视频列表卡片视图。coverUrl 为 10 分钟 presigned GET，无封面时为 null。
 */
public record VideoSummaryView(String publicId, String title, String coverUrl, VideoStatus status,
                               VideoVisibility visibility, Long durationMs, Instant createdAt,
                               String rejectReasonCode, String rejectReasonText) {

    public static VideoSummaryView of(Video video, ObjectStorage objectStorage, Duration coverTtl) {
        String coverUrl = video.coverKey() == null
                ? null
                : objectStorage.presignGet(video.coverKey(), coverTtl);
        return new VideoSummaryView(video.publicId(), video.title(), coverUrl, video.status(),
                video.visibility(), video.durationMs(), video.createdAt(),
                video.rejectReasonCode(), video.rejectReasonText());
    }
}
