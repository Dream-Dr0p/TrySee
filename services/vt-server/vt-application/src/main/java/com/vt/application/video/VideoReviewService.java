package com.vt.application.video;

import com.vt.application.port.AuditLogger;
import com.vt.application.port.ObjectStorage;
import com.vt.domain.common.DomainError;
import com.vt.domain.common.DomainException;
import com.vt.domain.video.Video;
import com.vt.domain.video.VideoRepository;
import com.vt.domain.video.VideoReview;
import com.vt.domain.video.VideoReviewRepository;
import com.vt.domain.video.VideoStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * 管理端审核：待审队列、审核详情、通过、拒绝、下架。
 *
 * <p>每个动作同事务写 {@code video_review} 与 {@code audit_log}。</p>
 */
@Service
public class VideoReviewService {

    private final VideoRepository videoRepository;
    private final VideoReviewRepository videoReviewRepository;
    private final ObjectStorage objectStorage;
    private final AuditLogger auditLogger;
    private final Duration playUrlTtl;
    private final Duration coverUrlTtl;

    public VideoReviewService(VideoRepository videoRepository, VideoReviewRepository videoReviewRepository,
                              ObjectStorage objectStorage, AuditLogger auditLogger,
                              @Value("${app.video.play-url-ttl}") Duration playUrlTtl,
                              @Value("${app.video.cover-url-ttl}") Duration coverUrlTtl) {
        this.videoRepository = videoRepository;
        this.videoReviewRepository = videoReviewRepository;
        this.objectStorage = objectStorage;
        this.auditLogger = auditLogger;
        this.playUrlTtl = playUrlTtl;
        this.coverUrlTtl = coverUrlTtl;
    }

    public VideoPageResult queue(Instant afterCreatedAt, Long afterId, int limit) {
        List<Video> rows = videoRepository.findReviewQueue(afterCreatedAt, afterId, limit + 1);
        boolean hasMore = rows.size() > limit;
        List<Video> items = hasMore ? rows.subList(0, limit) : rows;
        List<VideoSummaryView> views = items.stream()
                .map(video -> VideoSummaryView.of(video, objectStorage, coverUrlTtl))
                .toList();
        if (items.isEmpty()) {
            return new VideoPageResult(views, false, null, null);
        }
        Video last = items.get(items.size() - 1);
        return new VideoPageResult(views, hasMore, last.createdAt(), last.id());
    }

    /** 审核详情：私密视频也能签 120 秒预览地址，但绝不进入列表接口。 */
    public VideoDetailView detail(String publicId) {
        Video video = requireVisible(publicId);
        VideoSummaryView summary = VideoSummaryView.of(video, objectStorage, coverUrlTtl);
        String playUrl = null;
        Instant playExpiresAt = null;
        if (video.playKey() != null) {
            playUrl = objectStorage.presignGet(video.playKey(), playUrlTtl);
            playExpiresAt = Instant.now().plus(playUrlTtl);
        }
        return new VideoDetailView(summary, video.description(), videoRepository.findTags(video.id()),
                playUrl, playExpiresAt);
    }

    @Transactional
    public VideoSummaryView approve(long adminId, String publicId) {
        Video video = requireVisible(publicId);
        VideoStatus before = video.status();
        video.approve();
        return persist(video, adminId, VideoReview.Action.APPROVE, null, null, before);
    }

    @Transactional
    public VideoSummaryView reject(long adminId, String publicId, String reasonCode, String reasonText) {
        Video video = requireVisible(publicId);
        VideoStatus before = video.status();
        video.reject(reasonCode, reasonText);
        return persist(video, adminId, VideoReview.Action.REJECT, reasonCode, reasonText, before);
    }

    @Transactional
    public VideoSummaryView offline(long adminId, String publicId, String reasonText) {
        Video video = requireVisible(publicId);
        VideoStatus before = video.status();
        video.offline(reasonText);
        return persist(video, adminId, VideoReview.Action.OFFLINE, null, reasonText, before);
    }

    private VideoSummaryView persist(Video video, long adminId, VideoReview.Action action,
                                     String reasonCode, String reasonText, VideoStatus before) {
        videoRepository.update(video);
        videoReviewRepository.create(VideoReview.create(video.id(), adminId, action, reasonCode,
                reasonText, before, video.status()));
        auditLogger.log("ADMIN", adminId, "VIDEO_" + action.name(), "VIDEO", video.publicId(),
                "{\"status\":\"" + before + "\"}", "{\"status\":\"" + video.status() + "\"}");
        return VideoSummaryView.of(video, objectStorage, coverUrlTtl);
    }

    private Video requireVisible(String publicId) {
        return videoRepository.findByPublicId(publicId)
                .filter(video -> !video.deleted())
                .orElseThrow(() -> new DomainException(DomainError.NOT_FOUND));
    }
}
