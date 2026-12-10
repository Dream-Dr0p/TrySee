package com.vt.application.port;

import java.time.Duration;
import java.util.Optional;

/**
 * 验证码/频控的通用 KV 端口，具体由 Redis 实现。
 */
public interface SmsCodeStore {

    boolean has(String key);

    Optional<String> get(String key);

    void put(String key, String value, Duration ttl);

    void remove(String key);

    long increment(String key, Duration ttl);
}
