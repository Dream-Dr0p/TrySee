package com.vt.application.port;

import java.time.Duration;

/**
 * 固定窗口限流端口。web 层经此端口访问 Redis，避免直接依赖 infrastructure。
 */
public interface RequestRateLimiter {

    boolean tryAcquire(String key, int limit, Duration window);
}
