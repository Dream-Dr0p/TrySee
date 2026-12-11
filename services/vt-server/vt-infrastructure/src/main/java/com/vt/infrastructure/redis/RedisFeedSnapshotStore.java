package com.vt.infrastructure.redis;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vt.application.feed.FeedSnapshotItem;
import com.vt.application.port.FeedSnapshotStore;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Redis 推荐快照。只存对象 key 与展示字段，签名 URL 每次出页现签。
 *
 * <p>Redis 重启丢快照时前端收到 410 静默重建，不弹错误。</p>
 */
@Component
public class RedisFeedSnapshotStore implements FeedSnapshotStore {

    private static final String SNAPSHOT_PREFIX = "feed:";
    private static final String REQUEST_PREFIX = "feed:req:";

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    public RedisFeedSnapshotStore(StringRedisTemplate redis, ObjectMapper objectMapper) {
        this.redis = redis;
        this.objectMapper = objectMapper;
    }

    @Override
    public void save(long viewerId, String sessionId, List<FeedSnapshotItem> items, Duration ttl) {
        try {
            redis.opsForValue().set(key(viewerId, sessionId), objectMapper.writeValueAsString(items), ttl);
        } catch (Exception ex) {
            throw new IllegalStateException("推荐快照写入失败", ex);
        }
    }

    @Override
    public Optional<List<FeedSnapshotItem>> load(long viewerId, String sessionId) {
        String json = redis.opsForValue().get(key(viewerId, sessionId));
        if (json == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(objectMapper.readValue(json, new TypeReference<List<FeedSnapshotItem>>() {
            }));
        } catch (Exception ex) {
            // 结构不兼容视为过期，前端静默重建
            return Optional.empty();
        }
    }

    @Override
    public void deleteByViewer(long viewerId) {
        Set<String> keys = redis.keys(SNAPSHOT_PREFIX + viewerId + ":*");
        if (keys != null && !keys.isEmpty()) {
            redis.delete(keys);
        }
    }

    @Override
    public long incrementRequests(long viewerId, Duration ttl) {
        String key = REQUEST_PREFIX + viewerId;
        Long value = redis.opsForValue().increment(key);
        long count = value == null ? 0 : value;
        if (count == 1) {
            redis.expire(key, ttl);
        }
        return count;
    }

    private static String key(long viewerId, String sessionId) {
        return SNAPSHOT_PREFIX + viewerId + ":" + sessionId;
    }
}
