package com.vt.domain.video;

import java.time.Instant;
import java.util.Optional;

/**
 * 转码任务仓储端口。抢占必须带 status=PENDING 条件更新，避免重复转码。
 */
public interface TranscodeTaskRepository {

    TranscodeTask create(TranscodeTask task);

    Optional<TranscodeTask> findByVideoId(long videoId);

    /** 抢占一条到期的待执行任务；无任务返回空。 */
    Optional<TranscodeTask> claimNext(String owner, Instant now);

    void update(TranscodeTask task);

    /** 崩溃恢复：把 owner 为 self 的 RUNNING 任务重置为 PENDING 并归还重试额度。 */
    int resetRunningOwnedBy(String owner);
}
