package com.vt.web.config;

import com.vt.web.common.FeedRateLimitInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web 层装配：推荐接口统一挂限流拦截器。
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final FeedRateLimitInterceptor feedRateLimitInterceptor;

    public WebConfig(FeedRateLimitInterceptor feedRateLimitInterceptor) {
        this.feedRateLimitInterceptor = feedRateLimitInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(feedRateLimitInterceptor)
                .addPathPatterns("/api/v1/user/feed", "/api/v1/user/feed/**");
    }
}
