package com.vt.infrastructure.persistence;

import com.vt.domain.interaction.CommentStatus;
import com.vt.domain.interaction.VideoComment;
import com.vt.domain.interaction.VideoCommentRepository;
import com.vt.infrastructure.persistence.mapper.VideoCommentMapper;
import com.vt.infrastructure.persistence.po.IdCountRow;
import com.vt.infrastructure.persistence.po.VideoCommentPO;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class VideoCommentRepositoryImpl implements VideoCommentRepository {

    private final VideoCommentMapper videoCommentMapper;

    public VideoCommentRepositoryImpl(VideoCommentMapper videoCommentMapper) {
        this.videoCommentMapper = videoCommentMapper;
    }

    @Override
    public VideoComment create(VideoComment comment) {
        VideoCommentPO po = new VideoCommentPO();
        po.setPublicId(comment.publicId());
        po.setVideoId(comment.videoId());
        po.setUserId(comment.userId());
        po.setParentId(comment.parentId());
        po.setContent(comment.content());
        po.setStatus(comment.status().name());
        videoCommentMapper.insert(po);
        return findByPublicId(po.getPublicId())
                .orElseGet(() -> VideoComment.restore(po.getId(), po.getPublicId(), po.getVideoId(),
                        po.getUserId(), po.getParentId(), po.getContent(), CommentStatus.NORMAL, Instant.now()));
    }

    @Override
    public Optional<VideoComment> findByPublicId(String publicId) {
        return Optional.ofNullable(videoCommentMapper.findByPublicId(publicId)).map(this::toDomain);
    }

    @Override
    public List<VideoComment> findTopLevelPage(long videoId, Instant afterCreatedAt, Long afterId, int size) {
        LocalDateTime cursor = afterCreatedAt == null ? null
                : LocalDateTime.ofInstant(afterCreatedAt, ZoneOffset.UTC);
        return videoCommentMapper.findTopLevelPage(videoId, cursor, afterId, size).stream()
                .map(this::toDomain).toList();
    }

    @Override
    public List<VideoComment> findReplies(long parentId, int size) {
        return videoCommentMapper.findReplies(parentId, size).stream().map(this::toDomain).toList();
    }

    @Override
    public int countReplies(long parentId) {
        return videoCommentMapper.countReplies(parentId);
    }

    @Override
    public long countByVideo(long videoId) {
        return videoCommentMapper.countByVideo(videoId);
    }

    @Override
    public Map<Long, Long> countByVideoIds(List<Long> videoIds) {
        Map<Long, Long> counts = new HashMap<>();
        if (videoIds == null || videoIds.isEmpty()) {
            return counts;
        }
        for (IdCountRow row : videoCommentMapper.countByVideoIds(videoIds)) {
            counts.put(row.getVideoId(), row.getTotal() == null ? 0L : row.getTotal());
        }
        return counts;
    }

    @Override
    public void update(VideoComment comment) {
        videoCommentMapper.updateStatus(comment.id(), comment.status().name());
    }

    @Override
    public void deleteReplies(long parentId) {
        videoCommentMapper.deleteReplies(parentId);
    }

    private VideoComment toDomain(VideoCommentPO po) {
        return VideoComment.restore(po.getId(), po.getPublicId(), po.getVideoId(), po.getUserId(),
                po.getParentId(), po.getContent(), CommentStatus.valueOf(po.getStatus()),
                po.getCreatedAt() == null ? Instant.EPOCH : po.getCreatedAt().toInstant(ZoneOffset.UTC));
    }
}
