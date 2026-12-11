package com.vt.application.feed;

import com.github.f4b6a3.ulid.UlidCreator;
import com.vt.application.port.FeedExposureRepository;
import com.vt.application.port.FeedSnapshotStore;
import com.vt.application.port.ObjectStorage;
import com.vt.application.port.RecommendTokenCodec;
import com.vt.application.port.UserDirectory;
import com.vt.domain.common.DomainError;
import com.vt.domain.common.DomainException;
import com.vt.domain.feed.FeedCandidate;
import com.vt.domain.feed.FeedPolicy;
import com.vt.domain.feed.FeedTag;
import com.vt.domain.interaction.BehaviorEventRepository;
import com.vt.domain.interaction.VideoCommentRepository;
import com.vt.domain.interaction.VideoLikeRepository;
import com.vt.domain.user.UserRepository;
import com.vt.domain.video.VideoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 推荐流编排：召回 → 打分 → 曝光/频控 → 写快照 → 出页 → 埋点。
 *
 * <p>快照过期返回 {@code FEED_SESSION_EXPIRED}（410 + 4100），前端静默重建；
 * 埋点失败只记日志，绝不把推荐接口打成 500。</p>
 */
@Service
public class FeedService {

    private static final Logger log = LoggerFactory.getLogger(FeedService.class);

    private static final int INTEREST_RECALL_LIMIT = 200;
    private static final int NEW_CREATOR_RECALL_LIMIT = 50;
    private static final int HOT_RECALL_LIMIT = 50;
    private static final Duration NEW_USER_WINDOW = Duration.ofDays(7);
    private static final int MAX_PAGE_SIZE = 10;

    private final FeedCandidateRepository feedCandidateRepository;
    private final FeedSnapshotStore snapshotStore;
    private final FeedExposureRepository exposureRepository;
    private final VideoLikeRepository videoLikeRepository;
    private final VideoCommentRepository videoCommentRepository;
    private final BehaviorEventRepository behaviorEventRepository;
    private final UserRepository userRepository;
    private final UserDirectory userDirectory;
    private final RecommendTokenCodec recommendTokenCodec;
    private final ObjectStorage objectStorage;
    private final VideoRepository videoRepository;    private final FeedProperties properties;
    private final Duration playUrlTtl;
    private final Duration coverUrlTtl;

    public FeedService(FeedCandidateRepository feedCandidateRepository, FeedSnapshotStore snapshotStore,
                       FeedExposureRepository exposureRepository, VideoLikeRepository videoLikeRepository,
                       VideoCommentRepository videoCommentRepository, BehaviorEventRepository behaviorEventRepository,
                       UserRepository userRepository, UserDirectory userDirectory,
                       RecommendTokenCodec recommendTokenCodec, ObjectStorage objectStorage,
                       VideoRepository videoRepository, FeedProperties properties,
                       @Value("${app.video.play-url-ttl}") Duration playUrlTtl,
                       @Value("${app.video.cover-url-ttl}") Duration coverUrlTtl) {
        this.feedCandidateRepository = feedCandidateRepository;
        this.snapshotStore = snapshotStore;
        this.exposureRepository = exposureRepository;
        this.videoLikeRepository = videoLikeRepository;
        this.videoCommentRepository = videoCommentRepository;
        this.behaviorEventRepository = behaviorEventRepository;
        this.userRepository = userRepository;
        this.userDirectory = userDirectory;
        this.recommendTokenCodec = recommendTokenCodec;
        this.objectStorage = objectStorage;
        this.videoRepository = videoRepository;
        this.properties = properties;
        this.playUrlTtl = playUrlTtl;
        this.coverUrlTtl = coverUrlTtl;
    }

    /** 无 cursor：重建快照并出第一页。 */
    public FeedPageView refresh(long viewerId, String viewerPublicId, int limit) {
        int pageSize = normalizeLimit(limit);
        List<String> interestCodes = userRepository.findInterests(viewerId).stream()
                .map(tag -> tag.code())
                .toList();
        boolean coldStart = isColdStart(viewerId);

        String sessionId = UlidCreator.getUlid().toString();
        double explorationRatio = coldStart ? properties.getColdStartRatio() : properties.getExplorationRatio();
        int exploreLimit = Math.max(pageSize,
                (int) Math.ceil(properties.getSnapshotSize() * explorationRatio));

        List<FeedCandidate> candidates = feedCandidateRepository.recall(new FeedCandidateRepository.RecallQuery(
                viewerId, interestCodes, INTEREST_RECALL_LIMIT, NEW_CREATOR_RECALL_LIMIT,
                HOT_RECALL_LIMIT, exploreLimit));

        Instant now = Instant.now();
        Set<Long> exposed = exposureRepository.exposedVideoIds(
                viewerId, now.minus(Duration.ofHours(properties.getExposureDedupHours())));
        Map<Long, Integer> authorCounts = exposureRepository.authorExposureCounts(
                viewerId, LocalDate.now(ZoneOffset.UTC).atStartOfDay().toInstant(ZoneOffset.UTC));

        FeedPolicy.Weights weights = coldStart ? FeedPolicy.Weights.coldStart() : configuredWeights();
        List<FeedPolicy.Ranked> ranked = FeedPolicy.select(candidates, new FeedPolicy.Selection(
                interestCodes, weights, viewerPublicId + "|" + sessionId, exposed, authorCounts,
                properties.getAuthorDailyCap(), properties.getSnapshotSize()));

        List<FeedSnapshotItem> snapshot = ranked.stream().map(FeedService::toSnapshotItem).toList();
        snapshotStore.save(viewerId, sessionId, snapshot, properties.getSnapshotTtl());
        return render(viewerId, viewerPublicId, sessionId, snapshot, 0, pageSize);
    }

    /** 带 cursor：读快照出页；快照不存在或已过期抛 FEED_SESSION_EXPIRED。 */
    public FeedPageView page(long viewerId, String viewerPublicId, String sessionId, int offset, int limit) {
        if (sessionId == null || sessionId.isBlank() || offset < 0) {
            throw new DomainException(DomainError.PARAM_INVALID, "游标格式错误");
        }
        List<FeedSnapshotItem> snapshot = snapshotStore.load(viewerId, sessionId)
                .orElseThrow(() -> new DomainException(DomainError.FEED_SESSION_EXPIRED));
        if (offset > snapshot.size()) {
            throw new DomainException(DomainError.PARAM_INVALID, "游标超出快照范围");
        }
        return render(viewerId, viewerPublicId, sessionId, snapshot, offset, normalizeLimit(limit));
    }

    private FeedPageView render(long viewerId, String viewerPublicId, String sessionId,
                                List<FeedSnapshotItem> snapshot, int offset, int limit) {
        int from = Math.min(offset, snapshot.size());
        int to = Math.min(from + limit, snapshot.size());
        List<FeedSnapshotItem> slice = snapshot.subList(from, to);

        // 出页前兜底复查可见性：审核期内状态变化（下架/删除）不能从快照漏出
        Set<String> stillPublic = videoRepository.findPublishedPublicIds(
                slice.stream().map(FeedSnapshotItem::videoPublicId).toList());
        List<FeedSnapshotItem> visible = slice.stream()
                .filter(item -> stillPublic.contains(item.videoPublicId()))
                .toList();

        List<Long> videoIds = visible.stream().map(FeedSnapshotItem::videoId).toList();
        Map<Long, Long> likeCounts = videoIds.isEmpty() ? Map.of() : videoLikeRepository.countByVideoIds(videoIds);
        Set<Long> likedVideoIds = videoIds.isEmpty() ? Set.of() : videoLikeRepository.likedVideoIds(viewerId, videoIds);
        Map<Long, Long> commentCounts = videoIds.isEmpty()
                ? Map.of() : videoCommentRepository.countByVideoIds(videoIds);

        List<FeedCardView> cards = new ArrayList<>(visible.size());
        for (FeedSnapshotItem item : visible) {
            long likeCount = likeCounts.getOrDefault(item.videoId(), 0L);
            cards.add(new FeedCardView(
                    item.videoPublicId(),
                    item.playKey() == null ? null : objectStorage.presignGet(item.playKey(), playUrlTtl),
                    item.coverKey() == null ? null : objectStorage.presignGet(item.coverKey(), coverUrlTtl),
                    item.durationMs(),
                    new FeedAuthorView(item.authorPublicId(), item.authorNickname(), avatarUrl(item)),
                    item.tags(),
                    item.reasonKey(),
                    item.reasonParams(),
                    likeLevel(likeCount),
                    likedVideoIds.contains(item.videoId()),
                    commentCounts.getOrDefault(item.videoId(), 0L),
                    recommendTokenCodec.issue(viewerPublicId, item.authorPublicId(), item.videoPublicId())));
        }

        recordExposures(viewerId, sessionId, visible);
        boolean hasMore = to < snapshot.size();
        return new FeedPageView(cards, hasMore ? String.valueOf(to) : null, hasMore, sessionId);
    }

    private boolean isColdStart(long viewerId) {
        Instant registeredAt = userDirectory.registeredAt(viewerId);
        if (registeredAt == null || registeredAt.isBefore(Instant.now().minus(NEW_USER_WINDOW))) {
            return false;
        }
        if (behaviorEventRepository.hasAnyBehavior(viewerId)) {
            return false;
        }
        long requests = snapshotStore.incrementRequests(viewerId, Duration.ofDays(1));
        return requests <= properties.getColdStartRequests();
    }

    /** 埋点写库在出页之后，失败只记日志。 */
    private void recordExposures(long viewerId, String sessionId, List<FeedSnapshotItem> slice) {
        try {
            for (FeedSnapshotItem item : slice) {
                exposureRepository.record(viewerId, item.videoId(), item.authorId(), sessionId);
            }
        } catch (RuntimeException ex) {
            log.warn("推荐曝光写库失败，viewerId={} sessionId={}", viewerId, sessionId, ex);
        }
    }

    private FeedPolicy.Weights configuredWeights() {
        FeedProperties.Weight weight = properties.getWeight();
        return new FeedPolicy.Weights(weight.getTagAffinity(), weight.getQuality(), weight.getFreshness(),
                weight.getDiversity(), weight.getRandom());
    }

    private int normalizeLimit(int limit) {
        if (limit <= 0) {
            return properties.getPageSizeDefault();
        }
        return Math.min(limit, MAX_PAGE_SIZE);
    }

    private static String likeLevel(long count) {
        if (count >= 1000) {
            return "HIGH";
        }
        if (count >= 100) {
            return "MEDIUM";
        }
        if (count >= 10) {
            return "LOW";
        }
        return "NONE";
    }

    private static String avatarUrl(FeedSnapshotItem item) {
        String version = item.authorAvatarVersion();
        return version == null ? null : "/api/v1/user/avatar/" + item.authorPublicId() + "?v=" + version;
    }

    private static FeedSnapshotItem toSnapshotItem(FeedPolicy.Ranked ranked) {
        FeedCandidate candidate = ranked.candidate();
        List<FeedTag> tags = candidate.tags() == null ? List.of() : candidate.tags();
        return new FeedSnapshotItem(candidate.videoPublicId(), candidate.videoId(), candidate.authorId(),
                candidate.authorPublicId(), candidate.authorNickname(), candidate.authorAvatarVersion(),
                candidate.playKey(), candidate.coverKey(), candidate.durationMs(), tags, ranked.score(),
                ranked.reasonKey(), ranked.reasonParams());
    }
}
