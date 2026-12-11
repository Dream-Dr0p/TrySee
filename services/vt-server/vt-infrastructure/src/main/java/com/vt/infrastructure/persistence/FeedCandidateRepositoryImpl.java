package com.vt.infrastructure.persistence;

import com.vt.application.feed.FeedCandidateRepository;
import com.vt.domain.feed.FeedCandidate;
import com.vt.domain.feed.FeedTag;
import com.vt.infrastructure.persistence.mapper.FeedCandidateMapper;
import com.vt.infrastructure.persistence.po.FeedCandidateRow;
import com.vt.infrastructure.persistence.po.VideoTagRow;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 四路召回按 R1 → R2 → R3 → R4 合并，重复视频保留先命中的一路。
 */
@Repository
public class FeedCandidateRepositoryImpl implements FeedCandidateRepository {

    private static final long NEW_CREATOR_DAYS = 7;

    private final FeedCandidateMapper feedCandidateMapper;

    public FeedCandidateRepositoryImpl(FeedCandidateMapper feedCandidateMapper) {
        this.feedCandidateMapper = feedCandidateMapper;
    }

    @Override
    public List<FeedCandidate> recall(RecallQuery query) {
        Map<Long, FeedCandidateRow> rows = new LinkedHashMap<>();
        if (query.interestCodes() != null && !query.interestCodes().isEmpty()) {
            collect(rows, feedCandidateMapper.recallByInterest(
                    query.viewerId(), query.interestCodes(), query.interestLimit()));
        }
        collect(rows, feedCandidateMapper.recallByNewCreator(query.viewerId(), query.newCreatorLimit()));
        collect(rows, feedCandidateMapper.recallByAuthorHeat(query.viewerId(), query.hotLimit()));
        collect(rows, feedCandidateMapper.recallExplore(query.viewerId(), query.exploreLimit()));
        if (rows.isEmpty()) {
            return List.of();
        }

        Map<Long, List<FeedTag>> tags = new HashMap<>();
        for (VideoTagRow row : feedCandidateMapper.findTags(rows.keySet().stream().toList())) {
            tags.computeIfAbsent(row.getVideoId(), key -> new ArrayList<>())
                    .add(new FeedTag(row.getPublicId(), row.getCode(), row.getNameZh(), row.getNameEn(),
                            Boolean.TRUE.equals(row.getEnabled())));
        }

        Instant newCreatorCutoff = Instant.now().minus(NEW_CREATOR_DAYS, ChronoUnit.DAYS);
        return rows.values().stream()
                .map(row -> toDomain(row, tags.getOrDefault(row.getVideoId(), List.of()), newCreatorCutoff))
                .toList();
    }

    private static void collect(Map<Long, FeedCandidateRow> rows, List<FeedCandidateRow> recalled) {
        for (FeedCandidateRow row : recalled) {
            rows.putIfAbsent(row.getVideoId(), row);
        }
    }

    private static FeedCandidate toDomain(FeedCandidateRow row, List<FeedTag> tags, Instant newCreatorCutoff) {
        Instant publishedAt = row.getPublishedAt() == null ? null : row.getPublishedAt().toInstant(ZoneOffset.UTC);
        Instant authorCreatedAt = row.getAuthorCreatedAt() == null
                ? null : row.getAuthorCreatedAt().toInstant(ZoneOffset.UTC);
        boolean authorNew = authorCreatedAt != null && authorCreatedAt.isAfter(newCreatorCutoff);
        String sha256 = row.getAuthorAvatarSha256();
        String avatarVersion = sha256 == null ? null : sha256.substring(0, Math.min(8, sha256.length()));
        return new FeedCandidate(row.getVideoPublicId(), row.getVideoId(), row.getAuthorId(),
                row.getAuthorPublicId(), row.getAuthorNickname(), avatarVersion, row.getPlayKey(),
                row.getCoverKey(), row.getDurationMs() == null ? null : row.getDurationMs().longValue(),
                tags, publishedAt, authorNew,
                row.getLikeCount() == null ? 0L : row.getLikeCount(),
                row.getCommentCount() == null ? 0L : row.getCommentCount());
    }
}
