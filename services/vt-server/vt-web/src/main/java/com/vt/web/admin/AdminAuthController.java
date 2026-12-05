package com.vt.web.admin;

import com.vt.infrastructure.security.JwtCodec;
import com.vt.web.api.AdminAuthApi;
import com.vt.web.common.ErrorCode;
import com.vt.web.common.TraceIdFilter;
import com.vt.web.dto.AdminLoginRequest;
import com.vt.web.dto.AuthToken;
import com.vt.web.dto.AuthTokenResponse;
import com.vt.web.dto.RefreshTokenRequest;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

import java.util.Set;

/**
 * 管理端认证。
 *
 * <p>迭代 0 第 3 步：账号来自配置内存（{@code app.admin.*}），用于打通契约链路；
 * 第 5 步改为查 {@code admin_user} 表 + BCrypt。第 4 步接入统一异常处理后，
 * 这里的错误返回会收敛到 GlobalExceptionHandler。</p>
 */
@RestController
public class AdminAuthController implements AdminAuthApi {

    private static final Set<String> SEED_ROLES = Set.of("SUPER_ADMIN");

    private final JwtCodec jwtCodec;
    private final String seedUsername;
    private final String seedPassword;

    public AdminAuthController(JwtCodec jwtCodec,
                               @Value("${app.admin.username}") String seedUsername,
                               @Value("${app.admin.password}") String seedPassword) {
        this.jwtCodec = jwtCodec;
        this.seedUsername = seedUsername;
        this.seedPassword = seedPassword;
    }

    @Override
    public ResponseEntity<AuthTokenResponse> adminLogin(AdminLoginRequest request) {
        if (!seedUsername.equals(request.getUsername()) || !seedPassword.equals(request.getPassword())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(failure(ErrorCode.BAD_CREDENTIALS.code(), "账号或密码错误", "error.auth.badCredentials"));
        }
        return ResponseEntity.ok(success(issueTokens(1L)));
    }

    @Override
    public ResponseEntity<AuthTokenResponse> adminRefresh(RefreshTokenRequest request) {
        try {
            Claims claims = jwtCodec.parse(request.getRefreshToken());
            boolean valid = jwtCodec.isRefreshToken(claims)
                    && JwtCodec.CLIENT_ADMIN.equals(jwtCodec.clientType(claims));
            if (!valid) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(failure(ErrorCode.BAD_CREDENTIALS.code(), "刷新令牌无效", "error.auth.invalidRefreshToken"));
            }
            return ResponseEntity.ok(success(issueTokens(Long.parseLong(claims.getSubject()))));
        } catch (JwtException | IllegalArgumentException ex) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(failure(ErrorCode.BAD_CREDENTIALS.code(), "刷新令牌无效", "error.auth.invalidRefreshToken"));
        }
    }

    private AuthToken issueTokens(long adminId) {
        String access = jwtCodec.issueAccess(JwtCodec.CLIENT_ADMIN, "ADM-" + adminId, adminId, SEED_ROLES, 1);
        String refresh = jwtCodec.issueRefresh(JwtCodec.CLIENT_ADMIN, "ADM-" + adminId, adminId, SEED_ROLES, 1);
        AuthToken token = new AuthToken();
        token.setAccessToken(access);
        token.setRefreshToken(refresh);
        token.setExpiresIn((int) jwtCodec.accessTtlSeconds());
        return token;
    }

    private AuthTokenResponse success(AuthToken token) {
        AuthTokenResponse response = new AuthTokenResponse();
        response.setCode(ErrorCode.OK.code());
        response.setMessage(ErrorCode.OK.defaultMessage());
        response.setTraceId(TraceIdFilter.current());
        response.setData(token);
        return response;
    }

    private AuthTokenResponse failure(int code, String message, String i18nKey) {
        AuthTokenResponse response = new AuthTokenResponse();
        response.setCode(code);
        response.setMessage(message);
        response.setI18nKey(i18nKey);
        response.setTraceId(TraceIdFilter.current());
        return response;
    }
}
