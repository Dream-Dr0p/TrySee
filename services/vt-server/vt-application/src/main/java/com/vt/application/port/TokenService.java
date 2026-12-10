package com.vt.application.port;

import java.util.Set;

/**
 * JWT 端口。web 层只依赖本接口，不直接依赖 infrastructure 的 JwtCodec。
 */
public interface TokenService {

    String CLIENT_USER = "user";
    String CLIENT_ADMIN = "admin";

    IssuedToken issue(String clientType, long userId, String publicId, Set<String> roles, int tokenVersion);

    Claims parse(String token);

    record IssuedToken(String accessToken, String refreshToken, long expiresInSeconds) {
    }

    record Claims(long userId, String publicId, String clientType, Set<String> roles,
                  int tokenVersion, boolean refresh) {
    }
}
