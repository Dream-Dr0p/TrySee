package com.vt.domain.video;

import com.vt.domain.common.DomainError;
import com.vt.domain.common.DomainException;

import java.time.Instant;

/**
 * 转码任务。重试上限与退避在聚合内判定，Worker 只负责执行。
 */
public final class TranscodeTask {

    public static final int MAX_ATTEMPTS = 3;

    private final long id;
    private final long videoId;
    private Status status;
    private int attempts;
    private Instant nextRetryAt;
    private String owner;
    private String error;

    private TranscodeTask(long id, long videoId, Status status, int attempts, Instant nextRetryAt,
                          String owner, String error) {
        this.id = id;
        this.videoId = videoId;
        this.status = status;
        this.attempts = attempts;
        this.nextRetryAt = nextRetryAt;
        this.owner = owner;
        this.error = error;
    }

    public static TranscodeTask create(long videoId) {
        return new TranscodeTask(0L, videoId, Status.PENDING, 0, Instant.now(), null, null);
    }

    public static TranscodeTask restore(long id, long videoId, Status status, int attempts,
                                        Instant nextRetryAt, String owner, String error) {
        return new TranscodeTask(id, videoId, status, attempts, nextRetryAt, owner, error);
    }

    /** 抢占：PENDING → RUNNING，带 owner 便于崩溃恢复。 */
    public void markRunning(String owner) {
        requirePending();
        this.status = Status.RUNNING;
        this.owner = owner;
    }

    public void succeed() {
        this.status = Status.SUCCEEDED;
        this.owner = null;
        this.error = null;
    }

    /**
     * 记录一次失败。attempts 达到上限转 FAILED_PERMANENT，否则回到 PENDING 等待重试。
     *
     * @return true 表示还可重试（调用方据此把视频置 TRANSCODE_FAILED）
     */
    public boolean markFailed(String error, Instant now) {
        this.attempts = attempts + 1;
        this.error = error == null ? null : error.substring(0, Math.min(2000, error.length()));
        this.owner = null;
        if (attempts >= MAX_ATTEMPTS) {
            this.status = Status.FAILED_PERMANENT;
            return false;
        }
        this.status = Status.PENDING;
        this.nextRetryAt = now.plusSeconds(30);
        return true;
    }

    private void requirePending() {
        if (status != Status.PENDING) {
            throw new DomainException(DomainError.VIDEO_STATE_INVALID, "转码任务不在待执行状态");
        }
    }

    public long id() {
        return id;
    }

    public long videoId() {
        return videoId;
    }

    public Status status() {
        return status;
    }

    public int attempts() {
        return attempts;
    }

    public Instant nextRetryAt() {
        return nextRetryAt;
    }

    public String owner() {
        return owner;
    }

    public String error() {
        return error;
    }

    public enum Status {
        PENDING,
        RUNNING,
        SUCCEEDED,
        FAILED_PERMANENT
    }
}
