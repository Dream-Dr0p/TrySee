package com.vt.domain.feed;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 推荐打分的纯函数集合：五因子加权、曝光去重、作者频控、冷启动权重。
 *
 * <p>不依赖任何框架与外部 IO，便于单测直接覆盖。</p>
 */
public final class FeedPolicy {

    private static final int AUTHOR_DIVERSITY_SATURATION = 3;
    private static final double LIKE_QUALITY_SATURATION = 50.0;
    private static final double COMMENT_QUALITY_SATURATION = 20.0;
    private static final double FRESHNESS_HALF_LIFE_HOURS = 72.0;
    private static final Duration FRESH_REASON_WINDOW = Duration.ofHours(48);

    public static final String REASON_INTEREST = "interest";
    public static final String REASON_NEW_CREATOR = "new.creator";
    public static final String REASON_FRESH = "fresh";
    public static final String REASON_EXPLORE = "explore";

    private FeedPolicy() {
    }

    /** 打分权重。冷启动只调整兴趣与随机两项，合计仍为 1。 */
    public record Weights(double tagAffinity, double quality, double freshness, double diversity, double random) {

        public static Weights standard() {
            return new Weights(0.40, 0.25, 0.15, 0.10, 0.10);
        }

        public static Weights coldStart() {
            return new Weights(0.20, 0.25, 0.15, 0.10, 0.30);
        }
    }

    /**
     * 选品上下文。
     *
     * @param viewerInterestCodes  观看者兴趣标签 code
     * @param sessionSeed          会话种子（观看者 + sessionId），保证同一会话翻页顺序稳定
     * @param exposedVideoIds      24 小时内已曝光的视频
     * @param authorExposuresToday 作者当日已曝光次数
     * @param authorDailyCap       同一作者当日曝光上限
     */
    public record Selection(List<String> viewerInterestCodes, Weights weights, String sessionSeed,
                            Set<Long> exposedVideoIds, Map<Long, Integer> authorExposuresToday,
                            int authorDailyCap, int maxSize) {
    }

    public record Ranked(FeedCandidate candidate, double score, String reasonKey, List<String> reasonParams) {
    }

    /**
     * 贪心选品：每轮挑总分最高者，多样性因子随已入选作者数动态衰减。
     *
     * <p>曝光去重与作者频控只能在排序阶段做，SQL 硬过滤会导致候选不足与页码漂移。</p>
     */
    public static List<Ranked> select(List<FeedCandidate> candidates, Selection selection) {
        List<FeedCandidate> remaining = new ArrayList<>();
        for (FeedCandidate candidate : candidates) {
            if (selection.exposedVideoIds().contains(candidate.videoId())) {
                continue;
            }
            remaining.add(candidate);
        }

        Map<Long, Integer> authorCounts = new HashMap<>(selection.authorExposuresToday());
        List<Ranked> selected = new ArrayList<>();
        int maxSize = Math.min(selection.maxSize(), remaining.size());

        while (selected.size() < maxSize && !remaining.isEmpty()) {
            FeedCandidate best = null;
            double bestScore = Double.NEGATIVE_INFINITY;
            for (FeedCandidate candidate : remaining) {
                if (authorCounts.getOrDefault(candidate.authorId(), 0) >= selection.authorDailyCap()) {
                    continue;
                }
                double score = totalScore(candidate, selection, authorCounts);
                if (score > bestScore) {
                    bestScore = score;
                    best = candidate;
                }
            }
            if (best == null) {
                break;
            }
            remaining.remove(best);
            authorCounts.merge(best.authorId(), 1, Integer::sum);
            selected.add(new Ranked(best, bestScore, reasonKey(best, selection),
                    reasonParams(best, selection)));
        }
        return selected;
    }

    /** 五因子加权总分（多样性因子按当前已入选作者数计算）。 */
    public static double totalScore(FeedCandidate candidate, Selection selection,
                                    Map<Long, Integer> authorCounts) {
        Weights weights = selection.weights();
        double diversity = 1.0 - Math.min(
                authorCounts.getOrDefault(candidate.authorId(), 0) / (double) AUTHOR_DIVERSITY_SATURATION, 1.0);
        return weights.tagAffinity() * tagAffinity(candidate, selection.viewerInterestCodes())
                + weights.quality() * quality(candidate)
                + weights.freshness() * freshness(candidate.publishedAt(), Instant.now())
                + weights.diversity() * diversity
                + weights.random() * randomScore(selection.sessionSeed(), candidate.videoPublicId());
    }

    public static double tagAffinity(FeedCandidate candidate, List<String> viewerInterestCodes) {
        if (viewerInterestCodes == null || viewerInterestCodes.isEmpty()) {
            return 0.0;
        }
        long common = commonInterestCodes(candidate, viewerInterestCodes).size();
        return Math.min(common / (double) viewerInterestCodes.size(), 1.0);
    }

    public static double quality(FeedCandidate candidate) {
        double like = Math.min(candidate.likeCount() / LIKE_QUALITY_SATURATION, 1.0);
        double comment = Math.min(candidate.commentCount() / COMMENT_QUALITY_SATURATION, 1.0);
        return like * 0.7 + comment * 0.3;
    }

    public static double freshness(Instant publishedAt, Instant now) {
        if (publishedAt == null || now == null) {
            return 0.0;
        }
        double hours = Math.max(Duration.between(publishedAt, now).toMinutes(), 0) / 60.0;
        return Math.exp(-hours / FRESHNESS_HALF_LIFE_HOURS);
    }

    /** 同一会话内固定：种子含 sessionId，翻页不会重新随机。 */
    public static double randomScore(String sessionSeed, String videoPublicId) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(sessionSeed.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] digest = mac.doFinal(videoPublicId.getBytes(StandardCharsets.UTF_8));
            long value = 0;
            for (int i = 0; i < 8; i++) {
                value = (value << 8) | (digest[i] & 0xFFL);
            }
            return (value >>> 1) / (double) Long.MAX_VALUE;
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("HMAC 不可用", ex);
        }
    }

    public static String reasonKey(FeedCandidate candidate, Selection selection) {
        if (!commonInterestCodes(candidate, selection.viewerInterestCodes()).isEmpty()) {
            return REASON_INTEREST;
        }
        if (candidate.authorNew()) {
            return REASON_NEW_CREATOR;
        }
        if (candidate.publishedAt() != null
                && Duration.between(candidate.publishedAt(), Instant.now()).compareTo(FRESH_REASON_WINDOW) < 0) {
            return REASON_FRESH;
        }
        return REASON_EXPLORE;
    }

    /** 推荐理由参数只用稳定 code，中文由前端映射。 */
    public static List<String> reasonParams(FeedCandidate candidate, Selection selection) {
        return new ArrayList<>(commonInterestCodes(candidate, selection.viewerInterestCodes()));
    }

    public static Set<String> commonInterestCodes(FeedCandidate candidate, List<String> viewerInterestCodes) {
        if (viewerInterestCodes == null || viewerInterestCodes.isEmpty() || candidate.tags() == null) {
            return Set.of();
        }
        Set<String> viewerSet = new HashSet<>(viewerInterestCodes);
        Set<String> common = new HashSet<>();
        for (FeedTag tag : candidate.tags()) {
            if (viewerSet.contains(tag.code())) {
                common.add(tag.code());
            }
        }
        return common;
    }
}
