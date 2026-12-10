package com.vt.application.video;

import com.vt.application.port.ObjectStorage;
import com.vt.domain.common.DomainError;
import com.vt.domain.common.DomainException;
import com.vt.domain.video.Video;
import com.vt.domain.video.VideoRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * 作者侧读路径：我的视频、详情、播放鉴权、软删除。
 *
 * <p>不可见一律 404 + NOT_FOUND，不区分「无权限」与「不存在」，避免探测他人视频。</p>
 */
@Service
public class VideoQueryService {

    private final VideoRepository videoRepository;
    private final ObjectStorage objectStorage;
    private final Duration playUrlTtl;
    private final Duration coverUrlTtl;

    public VideoQueryService(VideoRepository videoRepository, ObjectStorage objectStorage,
                             @Value("${app.video.play-url-ttl}") Duration playUrlTtl,
                             @Value("${app.video.cover-url-ttl}") Duration coverUrlTtl) {
        this.videoRepository = videoRepository;
        this.objectStorage = objectStorage;
        this.playUrlTtl = playUrlTtl;
        this.coverUrlTtl = coverUrlTtl;
    }

    public VideoPageResult page(long userId, Instant afterCreatedAt, Long afterId, int limit) {
        List<Video> rows = videoRepository.findUserPage(userId, afterCreatedAt, afterId, limit + 1);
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

    public VideoDetailView detail(long userId, String publicId) {
        Video video = requireOwned(userId, publicId);
        return detailView(video, userId);
    }

    public PlayInfoView playInfo(long userId, String publicId) {
        Video video = videoRepository.findByPublicId(publicId)
                .filter(candidate -> !candidate.deleted())
                .filter(candidate -> candidate.isPlayableBy(userId))
                .orElseThrow(() -> new DomainException(DomainError.NOT_FOUND));
        Instant expiresAt = Instant.now().plus(playUrlTtl);
        String coverUrl = video.coverKey() == null ? null : objectStorage.presignGet(video.coverKey(), coverUrlTtl);
        return new PlayInfoView(objectStorage.presignGet(video.playKey(), playUrlTtl), expiresAt,
                video.durationMs(), coverUrl);
    }

    @Transactional
    public void delete(long userId, String publicId) {
        Video video = requireOwned(userId, publicId);
        video.delete();
        videoRepository.update(video);
    }

    private VideoDetailView detailView(Video video, long viewerId) {
        VideoSummaryView summary = VideoSummaryView.of(video, objectStorage, coverUrlTtl);
        String playUrl = null;
        Instant playExpiresAt = null;
        if (video.isPlayableBy(viewerId)) {
            playUrl = objectStorage.presignGet(video.playKey(), playUrlTtl);
            playExpiresAt = Instant.now().plus(playUrlTtl);
        }
        return new VideoDetailView(summary, video.description(), videoRepository.findTags(video.id()),
                playUrl, playExpiresAt);
    }

    private Video requireOwned(long userId, String publicId) {
        return videoRepository.findByPublicIdAndUserId(publicId, userId)
                .filter(video -> !video.deleted())
                .orElseThrow(() -> new DomainException(DomainError.NOT_FOUND));
    }
}
