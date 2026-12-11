package com.vt.infrastructure.persistence;

import com.vt.application.port.FeedExposureRepository;
import com.vt.infrastructure.persistence.mapper.RecommendationExposureMapper;
import com.vt.infrastructure.persistence.po.AuthorCountRow;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

@Repository
public class FeedExposureRepositoryImpl implements FeedExposureRepository {

    private final RecommendationExposureMapper exposureMapper;

    public FeedExposureRepositoryImpl(RecommendationExposureMapper exposureMapper) {
        this.exposureMapper = exposureMapper;
    }

    @Override
    public Set<Long> exposedVideoIds(long viewerId, Instant since) {
        return new HashSet<>(exposureMapper.exposedVideoIds(viewerId, toLocal(since)));
    }

    @Override
    public Map<Long, Integer> authorExposureCounts(long viewerId, Instant since) {
        Map<Long, Integer> counts = new HashMap<>();
        for (AuthorCountRow row : exposureMapper.authorCounts(viewerId, toLocal(since))) {
            counts.put(row.getAuthorId(), row.getTotal() == null ? 0 : row.getTotal().intValue());
        }
        return counts;
    }

    @Override
    public void record(long viewerId, long videoId, long authorId, String sessionId) {
        exposureMapper.insertIgnore(viewerId, videoId, authorId, sessionId);
    }

    private static LocalDateTime toLocal(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
