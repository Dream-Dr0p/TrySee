package com.vt.infrastructure.persistence;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.vt.domain.video.TranscodeTask;
import com.vt.domain.video.TranscodeTaskRepository;
import com.vt.infrastructure.persistence.mapper.TranscodeTaskMapper;
import com.vt.infrastructure.persistence.po.TranscodeTaskPO;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

@Repository
public class TranscodeTaskRepositoryImpl implements TranscodeTaskRepository {

    private final TranscodeTaskMapper mapper;

    public TranscodeTaskRepositoryImpl(TranscodeTaskMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public TranscodeTask create(TranscodeTask task) {
        TranscodeTaskPO po = new TranscodeTaskPO();
        po.setVideoId(task.videoId());
        po.setStatus(task.status().name());
        po.setAttempts(task.attempts());
        po.setNextRetryAt(LocalDateTime.now(ZoneOffset.UTC));
        mapper.insert(po);
        return toDomain(po);
    }

    @Override
    public Optional<TranscodeTask> findByVideoId(long videoId) {
        return Optional.ofNullable(mapper.selectOne(Wrappers.<TranscodeTaskPO>lambdaQuery()
                        .eq(TranscodeTaskPO::getVideoId, videoId)))
                .map(this::toDomain);
    }

    @Override
    public Optional<TranscodeTask> claimNext(String owner, Instant now) {
        Long id = mapper.findClaimableId(LocalDateTime.ofInstant(now, ZoneOffset.UTC));
        if (id == null) {
            return Optional.empty();
        }
        if (mapper.claim(id, owner) == 0) {
            return Optional.empty();
        }
        return Optional.ofNullable(mapper.selectById(id)).map(this::toDomain);
    }

    @Override
    public void update(TranscodeTask task) {
        mapper.update(null, Wrappers.<TranscodeTaskPO>lambdaUpdate()
                .eq(TranscodeTaskPO::getId, task.id())
                .set(TranscodeTaskPO::getStatus, task.status().name())
                .set(TranscodeTaskPO::getAttempts, task.attempts())
                .set(TranscodeTaskPO::getNextRetryAt,
                        task.nextRetryAt() == null ? null : LocalDateTime.ofInstant(task.nextRetryAt(), ZoneOffset.UTC))
                .set(TranscodeTaskPO::getOwner, task.owner())
                .set(TranscodeTaskPO::getError, task.error()));
    }

    @Override
    public int resetRunningOwnedBy(String owner) {
        return mapper.resetRunningOwnedBy(owner);
    }

    private TranscodeTask toDomain(TranscodeTaskPO po) {
        return TranscodeTask.restore(
                po.getId(),
                po.getVideoId(),
                TranscodeTask.Status.valueOf(po.getStatus()),
                po.getAttempts() == null ? 0 : po.getAttempts(),
                po.getNextRetryAt() == null ? null : po.getNextRetryAt().toInstant(ZoneOffset.UTC),
                po.getOwner(),
                po.getError());
    }
}
