package com.vt.infrastructure.persistence;

import com.vt.domain.interaction.VideoLikeRepository;
import com.vt.infrastructure.persistence.mapper.VideoLikeMapper;
import com.vt.infrastructure.persistence.po.IdCountRow;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Repository
public class VideoLikeRepositoryImpl implements VideoLikeRepository {

    private final VideoLikeMapper videoLikeMapper;

    public VideoLikeRepositoryImpl(VideoLikeMapper videoLikeMapper) {
        this.videoLikeMapper = videoLikeMapper;
    }

    @Override
    public void like(long userId, long videoId) {
        try {
            videoLikeMapper.insertIgnore(userId, videoId);
        } catch (DuplicateKeyException ex) {
            // 唯一键兜底：并发重复点赞视为成功
        }
    }

    @Override
    public void unlike(long userId, long videoId) {
        videoLikeMapper.delete(userId, videoId);
    }

    @Override
    public boolean liked(long userId, long videoId) {
        return videoLikeMapper.exists(userId, videoId) > 0;
    }

    @Override
    public long countByVideo(long videoId) {
        return videoLikeMapper.countByVideo(videoId);
    }

    @Override
    public Map<Long, Long> countByVideoIds(List<Long> videoIds) {
        Map<Long, Long> counts = new HashMap<>();
        if (videoIds == null || videoIds.isEmpty()) {
            return counts;
        }
        for (IdCountRow row : videoLikeMapper.countByVideoIds(videoIds)) {
            counts.put(row.getVideoId(), row.getTotal() == null ? 0L : row.getTotal());
        }
        return counts;
    }

    @Override
    public Set<Long> likedVideoIds(long userId, List<Long> videoIds) {
        if (videoIds == null || videoIds.isEmpty()) {
            return Set.of();
        }
        return new HashSet<>(videoLikeMapper.likedVideoIds(userId, videoIds));
    }
}
