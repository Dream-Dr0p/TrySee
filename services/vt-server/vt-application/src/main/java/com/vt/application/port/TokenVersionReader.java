package com.vt.application.port;

/**
 * 读取用户当前 token_version，供 JWT 过滤器校验「退出登录后旧 token 立即失效」。
 */
public interface TokenVersionReader {

    int currentVersion(long userId);
}
