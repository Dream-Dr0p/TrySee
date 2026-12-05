package com.vt.infrastructure.sms;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 开发环境短信验证码：真码写入 Redis，但固定为配置值（默认 123456），不发真实短信。
 *
 * <p>接真实短信服务商时替换本类实现，调用方（UserSmsController）不变。</p>
 */
@Component
public class DevSmsCodeStore {

    private static final String KEY_PREFIX = "vt:sms:";

    private final StringRedisTemplate redis;
    private final String devCode;
    private final Duration ttl;

    public DevSmsCodeStore(StringRedisTemplate redis,
                           @Value("${app.sms.dev-code:123456}") String devCode,
                           @Value("${app.sms.ttl:PT5M}") Duration ttl) {
        this.redis = redis;
        this.devCode = devCode;
        this.ttl = ttl;
    }

    public void issue(String phone) {
        redis.opsForValue().set(KEY_PREFIX + phone, devCode, ttl);
    }

    public boolean matches(String phone, String code) {
        String stored = redis.opsForValue().get(KEY_PREFIX + phone);
        return stored != null && stored.equals(code);
    }
}
