package com.vt.domain.video;

import com.vt.domain.common.DomainError;
import com.vt.domain.common.DomainException;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 视频状态机与可播判定。非法流转必须统一抛 VIDEO_STATE_INVALID。
 */
class VideoTest {

    private static final long AUTHOR = 7L;
    private static final long OTHER = 8L;

    private Video uploading(VideoVisibility visibility) {
        return Video.create("01KVIDEO0000000000000000001", AUTHOR, "标题", "描述",
                visibility, "video/202612/01KVIDEO0000000000000000001/original");
    }

    private Video pendingReview(VideoVisibility visibility) {
        Video video = uploading(visibility);
        video.assignOriginalKey("video/202612/01KVIDEO0000000000000000001/original.mp4");
        video.markUploaded(1024);
        video.markTranscoded("video/202612/01KVIDEO0000000000000000001/play.mp4",
                "video/202612/01KVIDEO0000000000000000001/cover.jpg", 2000);
        return video;
    }

    @Test
    void createStartsUploading() {
        Video video = uploading(VideoVisibility.PUBLIC);

        assertThat(video.status()).isEqualTo(VideoStatus.UPLOADING);
        assertThat(video.deleted()).isFalse();
    }

    @Test
    void completeMovesUploadingToTranscodingAndRecordsSize() {
        Video video = uploading(VideoVisibility.PUBLIC);

        video.assignOriginalKey("video/202612/x/original.mp4");
        video.markUploaded(2048);

        assertThat(video.status()).isEqualTo(VideoStatus.TRANSCODING);
        assertThat(video.originalKey()).endsWith("original.mp4");
        assertThat(video.sizeBytes()).isEqualTo(2048);
    }

    @Test
    void repeatedCompleteIsRejected() {
        Video video = uploading(VideoVisibility.PUBLIC);
        video.markUploaded(1);

        assertThatThrownBy(() -> video.markUploaded(1))
                .isInstanceOf(DomainException.class)
                .extracting(ex -> ((DomainException) ex).error())
                .isEqualTo(DomainError.VIDEO_STATE_INVALID);
    }

    @Test
    void publicVideoBecomesPublishedAndPlayable() {
        Video video = pendingReview(VideoVisibility.PUBLIC);
        assertThat(video.status()).isEqualTo(VideoStatus.PENDING_REVIEW);

        video.approve();

        assertThat(video.status()).isEqualTo(VideoStatus.PUBLISHED);
        assertThat(video.isPlayableBy(OTHER)).isTrue();
    }

    @Test
    void privateVideoBecomesApprovedAndOnlyAuthorCanPlay() {
        Video video = pendingReview(VideoVisibility.PRIVATE);

        video.approve();

        assertThat(video.status()).isEqualTo(VideoStatus.APPROVED);
        assertThat(video.isPlayableBy(AUTHOR)).isTrue();
        assertThat(video.isPlayableBy(OTHER)).isFalse();
    }

    @Test
    void pendingReviewIsNotPlayable() {
        Video video = pendingReview(VideoVisibility.PUBLIC);

        assertThat(video.isPlayableBy(AUTHOR)).isFalse();
    }

    @Test
    void rejectRequiresKnownReasonCode() {
        Video video = pendingReview(VideoVisibility.PUBLIC);

        assertThatThrownBy(() -> video.reject("WHATEVER", null))
                .isInstanceOf(DomainException.class)
                .extracting(ex -> ((DomainException) ex).error())
                .isEqualTo(DomainError.PARAM_INVALID);

        video.reject("CONTENT_VIOLATION", "含有违规内容");

        assertThat(video.status()).isEqualTo(VideoStatus.REJECTED);
        assertThat(video.rejectReasonCode()).isEqualTo("CONTENT_VIOLATION");
        assertThat(video.isPlayableBy(AUTHOR)).isFalse();
    }

    @Test
    void offlineRequiresPublishedOrApprovedAndReason() {
        Video video = pendingReview(VideoVisibility.PUBLIC);
        video.approve();

        assertThatThrownBy(() -> video.offline("  "))
                .isInstanceOf(DomainException.class)
                .extracting(ex -> ((DomainException) ex).error())
                .isEqualTo(DomainError.PARAM_INVALID);

        video.offline("被举报侵权");

        assertThat(video.status()).isEqualTo(VideoStatus.OFFLINE);
        assertThat(video.isPlayableBy(OTHER)).isFalse();
    }

    @Test
    void rejectAfterOfflineIsInvalid() {
        Video video = pendingReview(VideoVisibility.PUBLIC);
        video.approve();
        video.offline("下架");

        assertThatThrownBy(() -> video.reject("OTHER", null))
                .isInstanceOf(DomainException.class)
                .extracting(ex -> ((DomainException) ex).error())
                .isEqualTo(DomainError.VIDEO_STATE_INVALID);
    }

    @Test
    void deleteIsSoftAndHidesPlayback() {
        Video video = pendingReview(VideoVisibility.PUBLIC);
        video.approve();

        video.delete();

        assertThat(video.status()).isEqualTo(VideoStatus.DELETED);
        assertThat(video.deleted()).isTrue();
        assertThat(video.isPlayableBy(AUTHOR)).isFalse();
    }

    @Test
    void deleteFromPermanentFailureIsInvalid() {
        Video video = uploading(VideoVisibility.PUBLIC);
        video.markUploaded(1);
        video.markTranscodeFailed(true);

        assertThatThrownBy(video::delete)
                .isInstanceOf(DomainException.class)
                .extracting(ex -> ((DomainException) ex).error())
                .isEqualTo(DomainError.VIDEO_STATE_INVALID);
    }

    @Test
    void transcodeFailuresGetThreeAttemptsBeforePermanent() {
        TranscodeTask task = TranscodeTask.create(1L);
        Instant now = Instant.now();

        task.markRunning("worker-1");
        assertThat(task.markFailed("ffmpeg error 1", now)).isTrue();
        assertThat(task.status()).isEqualTo(TranscodeTask.Status.PENDING);
        assertThat(task.attempts()).isEqualTo(1);

        task.markRunning("worker-1");
        assertThat(task.markFailed("ffmpeg error 2", now)).isTrue();

        task.markRunning("worker-1");
        assertThat(task.markFailed("ffmpeg error 3", now)).isFalse();
        assertThat(task.status()).isEqualTo(TranscodeTask.Status.FAILED_PERMANENT);
        assertThat(task.attempts()).isEqualTo(TranscodeTask.MAX_ATTEMPTS);
    }

    @Test
    void retryOnlyAllowedFromTranscodeFailed() {
        Video video = uploading(VideoVisibility.PUBLIC);
        video.markUploaded(1);
        video.markTranscodeFailed(false);

        video.retryTranscoding();
        assertThat(video.status()).isEqualTo(VideoStatus.TRANSCODING);

        assertThatThrownBy(video::retryTranscoding)
                .isInstanceOf(DomainException.class)
                .extracting(ex -> ((DomainException) ex).error())
                .isEqualTo(DomainError.VIDEO_STATE_INVALID);
    }
}
