package com.vt.infrastructure.persistence;

import com.vt.domain.interaction.BehaviorAction;
import com.vt.domain.interaction.BehaviorEventRepository;
import com.vt.infrastructure.persistence.mapper.BehaviorEventMapper;
import org.springframework.stereotype.Repository;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Repository
public class BehaviorEventRepositoryImpl implements BehaviorEventRepository {

    private final BehaviorEventMapper behaviorEventMapper;

    public BehaviorEventRepositoryImpl(BehaviorEventMapper behaviorEventMapper) {
        this.behaviorEventMapper = behaviorEventMapper;
    }

    @Override
    public void record(long userId, long videoId, BehaviorAction action, String reasonCode) {
        behaviorEventMapper.insert(userId, videoId, action.name(), reasonCode);
    }

    @Override
    public boolean hasAnyBehavior(long userId) {
        return behaviorEventMapper.countByUser(userId) > 0;
    }

    @Override
    public Set<Long> notInterestedVideoIds(long userId) {
        return new HashSet<>(behaviorEventMapper.notInterestedVideoIds(userId));
    }

    @Override
    public List<Long> findVideosByAction(long userId, BehaviorAction action, int limit) {
        return behaviorEventMapper.findVideosByAction(userId, action.name(), limit);
    }
}
