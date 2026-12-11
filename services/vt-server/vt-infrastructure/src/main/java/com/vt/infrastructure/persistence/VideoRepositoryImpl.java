package com.vt.infrastructure.persistence;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.vt.domain.interest.InterestTag;
import com.vt.domain.video.Video;
import com.vt.domain.video.VideoRepository;
import com.vt.domain.video.VideoStatus;
import com.vt.domain.video.VideoVisibility;
import com.vt.infrastructure.persistence.mapper.VideoMapper;
import com.vt.infrastructure.persistence.mapper.VideoTagMapper;
import com.vt.infrastructure.persistence.po.InterestTagPO;
import com.vt.infrastructure.persistence.po.VideoPO;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Repository
public class VideoRepositoryImpl implements VideoRepository {

    private final VideoMapper videoMapper;
    private final VideoTagMapper videoTagMapper;

    public VideoRepositoryImpl(VideoMapper videoMapper, VideoTagMapper videoTagMapper) {
        this.videoMapper = videoMapper;
        this.videoTagMapper = videoTagMapper;
    }

    @Override
    public Optional<Video> findByPublicId(String publicId) {
        return Optional.ofNullable(videoMapper.selectOne(Wrappers.<VideoPO>lambdaQuery()
                        .eq(VideoPO::getPublicId, publicId)
                        .isNull(VideoPO::getDeletedAt)))
                .map(this::toDomain);
    }

    @Override
    public Optional<Video> findByPublicIdAndUserId(String publicId, long userId) {
        return Optional.ofNullable(videoMapper.selectOne(Wrappers.<VideoPO>lambdaQuery()
                        .eq(VideoPO::getPublicId, publicId)
                        .eq(VideoPO::getUserId, userId)
                        .isNull(VideoPO::getDeletedAt)))
                .map(this::toDomain);
    }

    @Override
    public Optional<Video> findById(long id) {
        VideoPO po = videoMapper.selectById(id);
        if (po == null || po.getDeletedAt() != null) {
            return Optional.empty();
        }
        return Optional.of(toDomain(po));
    }

    @Override
    public Video create(Video video) {
        VideoPO po = new VideoPO();
        po.setPublicId(video.publicId());
        po.setUserId(video.userId());
        po.setTitle(video.title());
        po.setDescription(video.description());
        po.setVisibility(video.visibility().name());
        po.setStatus(video.status().name());
        po.setOriginalKey(video.originalKey());
        po.setPlayKey(video.playKey());
        po.setCoverKey(video.coverKey());
        po.setDurationMs(video.durationMs() == null ? null : video.durationMs().intValue());
        po.setSizeBytes(video.sizeBytes());
        po.setPublishedAt(video.publishedAt() == null ? null
                : LocalDateTime.ofInstant(video.publishedAt(), ZoneOffset.UTC));
        videoMapper.insert(po);
        return toDomain(videoMapper.selectById(po.getId()));
    }

    @Override
    public void update(Video video) {
        videoMapper.update(null, Wrappers.<VideoPO>lambdaUpdate()
                .eq(VideoPO::getId, video.id())
                .set(VideoPO::getTitle, video.title())
                .set(VideoPO::getDescription, video.description())
                .set(VideoPO::getStatus, video.status().name())
                .set(VideoPO::getOriginalKey, video.originalKey())
                .set(VideoPO::getPlayKey, video.playKey())
                .set(VideoPO::getCoverKey, video.coverKey())
                .set(VideoPO::getDurationMs, video.durationMs() == null ? null : video.durationMs().intValue())
                .set(VideoPO::getSizeBytes, video.sizeBytes())
                .set(VideoPO::getRejectReasonCode, video.rejectReasonCode())
                .set(VideoPO::getRejectReasonText, video.rejectReasonText())
                .set(VideoPO::getPublishedAt, video.publishedAt() == null ? null
                        : LocalDateTime.ofInstant(video.publishedAt(), ZoneOffset.UTC))
                .set(VideoPO::getDeletedAt, video.deleted() ? LocalDateTime.now(ZoneOffset.UTC) : null));
    }

    @Override
    public List<Video> findUserPage(long userId, Instant afterCreatedAt, Long afterId, int size) {
        var wrapper = Wrappers.<VideoPO>lambdaQuery()
                .eq(VideoPO::getUserId, userId)
                .isNull(VideoPO::getDeletedAt);
        if (afterCreatedAt != null && afterId != null) {
            LocalDateTime cursor = LocalDateTime.ofInstant(afterCreatedAt, ZoneOffset.UTC);
            wrapper.and(w -> w.lt(VideoPO::getCreatedAt, cursor)
                    .or(nested -> nested.eq(VideoPO::getCreatedAt, cursor).lt(VideoPO::getId, afterId)));
        }
        wrapper.orderByDesc(VideoPO::getCreatedAt, VideoPO::getId).last("LIMIT " + size);
        return videoMapper.selectList(wrapper).stream().map(this::toDomain).toList();
    }

    @Override
    public List<Video> findReviewQueue(Instant afterCreatedAt, Long afterId, int size) {
        var wrapper = Wrappers.<VideoPO>lambdaQuery()
                .eq(VideoPO::getStatus, VideoStatus.PENDING_REVIEW.name())
                .isNull(VideoPO::getDeletedAt);
        if (afterCreatedAt != null && afterId != null) {
            LocalDateTime cursor = LocalDateTime.ofInstant(afterCreatedAt, ZoneOffset.UTC);
            wrapper.and(w -> w.gt(VideoPO::getCreatedAt, cursor)
                    .or(nested -> nested.eq(VideoPO::getCreatedAt, cursor).gt(VideoPO::getId, afterId)));
        }
        wrapper.orderByAsc(VideoPO::getCreatedAt, VideoPO::getId).last("LIMIT " + size);
        return videoMapper.selectList(wrapper).stream().map(this::toDomain).toList();
    }

    @Override
    public void replaceTags(long videoId, List<Long> tagIds) {
        videoTagMapper.deleteByVideoId(videoId);
        for (Long tagId : tagIds) {
            videoTagMapper.insert(videoId, tagId);
        }
    }

    @Override
    public List<InterestTag> findTags(long videoId) {
        return videoTagMapper.findTags(videoId).stream().map(VideoRepositoryImpl::toTag).toList();
    }

    @Override
    public Set<String> findPublishedPublicIds(List<String> publicIds) {
        if (publicIds == null || publicIds.isEmpty()) {
            return Set.of();
        }
        return new HashSet<>(videoMapper.selectPublishedPublicIds(publicIds));
    }

    private Video toDomain(VideoPO po) {
        return Video.restore(
                po.getId(),
                po.getPublicId(),
                po.getUserId(),
                po.getTitle(),
                po.getDescription(),
                VideoVisibility.valueOf(po.getVisibility()),
                VideoStatus.valueOf(po.getStatus()),
                po.getOriginalKey(),
                po.getPlayKey(),
                po.getCoverKey(),
                po.getDurationMs() == null ? null : po.getDurationMs().longValue(),
                po.getSizeBytes(),
                po.getRejectReasonCode(),
                po.getRejectReasonText(),
                po.getPublishedAt() == null ? null : po.getPublishedAt().toInstant(ZoneOffset.UTC),
                po.getDeletedAt() != null,
                po.getCreatedAt() == null ? Instant.EPOCH : po.getCreatedAt().toInstant(ZoneOffset.UTC));
    }

    private static InterestTag toTag(InterestTagPO po) {
        return InterestTag.restore(po.getId(), po.getPublicId(), po.getCode(), po.getNameZh(),
                po.getNameEn(), po.getSort() == null ? 0 : po.getSort(),
                Boolean.TRUE.equals(po.getEnabled()));
    }
}
