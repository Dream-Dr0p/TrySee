package com.vt.infrastructure.sms;

import com.vt.application.port.SmsCodeStore;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;

/**
 * Redis 验证码存储。键与 TTL 由应用层决定，这里只做通用 KV 操作。
 */
@Component
public class RedisSmsCodeStore implements SmsCodeStore {

    private final StringRedisTemplate redis;

    public RedisSmsCodeStore(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public boolean has(String key) {
        return Boolean.TRUE.equals(redis.hasKey(key));
    }

    @Override
    public Optional<String> get(String key) {
        return Optional.ofNullable(redis.opsForValue().get(key));
    }

    @Override
    public void put(String key, String value, Duration ttl) {
        redis.opsForValue().set(key, value, ttl);
    }

    @Override
    public void remove(String key) {
        redis.delete(key);
    }

    @Override
    public long increment(String key, Duration ttl) {
        Long count = redis.opsForValue().increment(key);
        long value = count == null ? 0 : count;
        if (value == 1) {
            redis.expire(key, ttl);
        }
        return value;
    }
}
