package com.vt.infrastructure.redis;

import com.vt.application.port.RequestRateLimiter;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 固定窗口限流：INCR + 首次设置 TTL。窗口内超过阈值返回 false。
 */
@Component
public class RedisRequestRateLimiter implements RequestRateLimiter {

    private final StringRedisTemplate redis;

    public RedisRequestRateLimiter(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public boolean tryAcquire(String key, int limit, Duration window) {
        Long count = redis.opsForValue().increment(key);
        if (count != null && count == 1L) {
            redis.expire(key, window);
        }
        return count == null || count <= limit;
    }
}
