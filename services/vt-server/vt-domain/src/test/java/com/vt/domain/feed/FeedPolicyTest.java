package com.vt.domain.feed;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 打分、曝光去重、作者频控、冷启动分支。全部纯函数，不碰数据库与 Redis。
 */
class FeedPolicyTest {

    private static final Instant PUBLISHED = Instant.now().minusSeconds(600);
    private static final FeedTag TRAVEL = new FeedTag("01JTAG00000000000000000001", "travel", "旅行", "Travel", true);
    private static final FeedTag COFFEE = new FeedTag("01JTAG00000000000000000003", "coffee", "咖啡", "Coffee", true);

    private FeedCandidate candidate(long videoId, long authorId, List<FeedTag> tags,
                                    boolean newAuthor, long likes, long comments) {
        return new FeedCandidate("01KVIDEO00000000000000000" + videoId, videoId, authorId,
                "01KUSER000000000000000000" + authorId, "作者" + authorId, "abcdef12",
                "video/202612/v/play.mp4", "video/202612/v/cover.jpg", 2000L, tags, PUBLISHED,
                newAuthor, likes, comments);
    }

    private FeedPolicy.Selection selection(List<String> interests, Set<Long> exposed,
                                          Map<Long, Integer> authorCounts, int cap, int maxSize) {
        return new FeedPolicy.Selection(interests, FeedPolicy.Weights.standard(),
                "viewer-1|session-1", exposed, authorCounts, cap, maxSize);
    }

    @Test
    void interestCandidateOutranksUnrelatedOne() {
        FeedCandidate related = candidate(1, 10, List.of(TRAVEL), false, 0, 0);
        FeedCandidate unrelated = candidate(2, 11, List.of(COFFEE), false, 0, 0);

        List<FeedPolicy.Ranked> ranked = FeedPolicy.select(List.of(unrelated, related),
                selection(List.of("travel"), Set.of(), Map.of(), 2, 10));

        assertThat(ranked).hasSize(2);
        assertThat(ranked.get(0).candidate().videoId()).isEqualTo(1);
        assertThat(ranked.get(0).reasonKey()).isEqualTo(FeedPolicy.REASON_INTEREST);
        assertThat(ranked.get(0).reasonParams()).containsExactly("travel");
    }

    @Test
    void exposedVideoIsDropped() {
        FeedCandidate exposed = candidate(1, 10, List.of(TRAVEL), false, 0, 0);
        FeedCandidate fresh = candidate(2, 11, List.of(TRAVEL), false, 0, 0);

        List<FeedPolicy.Ranked> ranked = FeedPolicy.select(List.of(exposed, fresh),
                selection(List.of("travel"), Set.of(1L), Map.of(), 2, 10));

        assertThat(ranked).hasSize(1);
        assertThat(ranked.get(0).candidate().videoId()).isEqualTo(2);
    }

    @Test
    void sameAuthorIsCappedByDailyLimit() {
        FeedCandidate first = candidate(1, 10, List.of(TRAVEL), false, 0, 0);
        FeedCandidate second = candidate(2, 10, List.of(TRAVEL), false, 0, 0);
        FeedCandidate other = candidate(3, 11, List.of(TRAVEL), false, 0, 0);

        List<FeedPolicy.Ranked> ranked = FeedPolicy.select(List.of(first, second, other),
                selection(List.of("travel"), Set.of(), Map.of(), 1, 10));

        assertThat(ranked).hasSize(2);
        assertThat(ranked.stream().filter(r -> r.candidate().authorId() == 10).count()).isEqualTo(1);
    }

    @Test
    void authorAlreadyAtCapTodayIsSkipped() {
        FeedCandidate candidate = candidate(1, 10, List.of(TRAVEL), false, 0, 0);

        List<FeedPolicy.Ranked> ranked = FeedPolicy.select(List.of(candidate),
                selection(List.of("travel"), Set.of(), Map.of(10L, 2), 2, 10));

        assertThat(ranked).isEmpty();
    }

    @Test
    void newCreatorGetsNewCreatorReason() {
        FeedCandidate newAuthor = candidate(1, 10, List.of(COFFEE), true, 0, 0);

        FeedPolicy.Selection coldStart = new FeedPolicy.Selection(List.of("travel"),
                FeedPolicy.Weights.coldStart(), "viewer-1|cold", Set.of(), Map.of(), 2, 10);
        List<FeedPolicy.Ranked> ranked = FeedPolicy.select(List.of(newAuthor), coldStart);

        assertThat(ranked.get(0).reasonKey()).isEqualTo(FeedPolicy.REASON_NEW_CREATOR);
    }

    @Test
    void unrelatedOldCandidateFallsBackToExplore() {
        FeedCandidate old = new FeedCandidate("01KVIDEO0000000000000000009", 9, 10,
                "01KUSER000000000000000000", "作者", null, "play.mp4", null, 2000L,
                List.of(COFFEE), Instant.now().minusSeconds(60L * 60 * 24 * 30), false, 0, 0);

        FeedPolicy.Selection coldStart = new FeedPolicy.Selection(List.of("travel"),
                FeedPolicy.Weights.coldStart(), "viewer-1|cold", Set.of(), Map.of(), 2, 10);
        List<FeedPolicy.Ranked> ranked = FeedPolicy.select(List.of(old), coldStart);

        assertThat(ranked.get(0).reasonKey()).isEqualTo(FeedPolicy.REASON_EXPLORE);
    }

    @Test
    void randomScoreIsStableWithinSameSession() {
        double first = FeedPolicy.randomScore("viewer|session", "01KVIDEO0000000000000000001");
        double second = FeedPolicy.randomScore("viewer|session", "01KVIDEO0000000000000000001");
        double other = FeedPolicy.randomScore("viewer|session2", "01KVIDEO0000000000000000001");

        assertThat(first).isEqualTo(second);
        assertThat(first).isNotEqualTo(other);
        assertThat(first).isBetween(0.0, 1.0);
    }
}
