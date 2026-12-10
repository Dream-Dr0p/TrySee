package com.vt.application.user;

/**
 * 登录结果，供接口层组装 AuthTokenResponse。
 */
public record AuthResult(String accessToken, String refreshToken, long expiresInSeconds, boolean profileCompleted) {
}
