package com.vt.web.common;

import com.vt.application.port.RequestRateLimiter;
import com.vt.web.security.AuthPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.Duration;

/**
 * 推荐接口限流：60 次 / 分钟 / 观看者。经 application 端口访问 Redis，不直接依赖 infrastructure。
 */
@Component
public class FeedRateLimitInterceptor implements HandlerInterceptor {

    private static final int LIMIT_PER_MINUTE = 60;
    private static final String KEY_PREFIX = "rate:feed:";

    private final RequestRateLimiter requestRateLimiter;

    public FeedRateLimitInterceptor(RequestRateLimiter requestRateLimiter) {
        this.requestRateLimiter = requestRateLimiter;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthPrincipal principal)) {
            return true;
        }
        if (!requestRateLimiter.tryAcquire(KEY_PREFIX + principal.id(), LIMIT_PER_MINUTE, Duration.ofMinutes(1))) {
            throw new BizException(ErrorCode.RATE_LIMITED);
        }
        return true;
    }
}
