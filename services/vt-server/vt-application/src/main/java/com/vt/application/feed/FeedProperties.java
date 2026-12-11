package com.vt.application.feed;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 推荐配置。权重与阈值全部走配置，调参不需要改代码。
 */
@Component
@ConfigurationProperties(prefix = "app.feed")
public class FeedProperties {

    private Duration snapshotTtl = Duration.ofMinutes(30);
    private int snapshotSize = 90;
    private int pageSizeDefault = 10;
    private double explorationRatio = 0.2;
    private double coldStartRatio = 0.4;
    private int coldStartRequests = 3;
    private int exposureDedupHours = 24;
    private int authorDailyCap = 2;
    private Weight weight = new Weight();

    public static class Weight {

        private double tagAffinity = 0.40;
        private double quality = 0.25;
        private double freshness = 0.15;
        private double diversity = 0.10;
        private double random = 0.10;

        public double getTagAffinity() {
            return tagAffinity;
        }

        public void setTagAffinity(double tagAffinity) {
            this.tagAffinity = tagAffinity;
        }

        public double getQuality() {
            return quality;
        }

        public void setQuality(double quality) {
            this.quality = quality;
        }

        public double getFreshness() {
            return freshness;
        }

        public void setFreshness(double freshness) {
            this.freshness = freshness;
        }

        public double getDiversity() {
            return diversity;
        }

        public void setDiversity(double diversity) {
            this.diversity = diversity;
        }

        public double getRandom() {
            return random;
        }

        public void setRandom(double random) {
            this.random = random;
        }
    }

    public Duration getSnapshotTtl() {
        return snapshotTtl;
    }

    public void setSnapshotTtl(Duration snapshotTtl) {
        this.snapshotTtl = snapshotTtl;
    }

    public int getSnapshotSize() {
        return snapshotSize;
    }

    public void setSnapshotSize(int snapshotSize) {
        this.snapshotSize = snapshotSize;
    }

    public int getPageSizeDefault() {
        return pageSizeDefault;
    }

    public void setPageSizeDefault(int pageSizeDefault) {
        this.pageSizeDefault = pageSizeDefault;
    }

    public double getExplorationRatio() {
        return explorationRatio;
    }

    public void setExplorationRatio(double explorationRatio) {
        this.explorationRatio = explorationRatio;
    }

    public double getColdStartRatio() {
        return coldStartRatio;
    }

    public void setColdStartRatio(double coldStartRatio) {
        this.coldStartRatio = coldStartRatio;
    }

    public int getColdStartRequests() {
        return coldStartRequests;
    }

    public void setColdStartRequests(int coldStartRequests) {
        this.coldStartRequests = coldStartRequests;
    }

    public int getExposureDedupHours() {
        return exposureDedupHours;
    }

    public void setExposureDedupHours(int exposureDedupHours) {
        this.exposureDedupHours = exposureDedupHours;
    }

    public int getAuthorDailyCap() {
        return authorDailyCap;
    }

    public void setAuthorDailyCap(int authorDailyCap) {
        this.authorDailyCap = authorDailyCap;
    }

    public Weight getWeight() {
        return weight;
    }

    public void setWeight(Weight weight) {
        this.weight = weight;
    }
}
