package com.vt.web.admin;

import com.vt.application.port.TokenInvalidException;
import com.vt.application.port.TokenService;
import com.vt.web.api.AdminAuthApi;
import com.vt.web.common.ErrorCode;
import com.vt.web.common.TraceIdFilter;
import com.vt.web.dto.AdminLoginRequest;
import com.vt.web.dto.AuthToken;
import com.vt.web.dto.AuthTokenResponse;
import com.vt.web.dto.RefreshTokenRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

import java.util.Set;

/**
 * 管理端认证。迭代 1 仍使用配置种子账号，只把 JWT 能力收敛到 application 端口。
 */
@RestController
public class AdminAuthController implements AdminAuthApi {

    private static final Set<String> SEED_ROLES = Set.of("SUPER_ADMIN");

    private final TokenService tokenService;
    private final String seedUsername;
    private final String seedPassword;

    public AdminAuthController(TokenService tokenService,
                               @Value("${app.admin.username}") String seedUsername,
                               @Value("${app.admin.password}") String seedPassword) {
        this.tokenService = tokenService;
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
            TokenService.Claims claims = tokenService.parse(request.getRefreshToken());
            boolean valid = claims.refresh() && TokenService.CLIENT_ADMIN.equals(claims.clientType());
            if (!valid) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(failure(ErrorCode.BAD_CREDENTIALS.code(), "刷新令牌无效", "error.auth.invalidRefreshToken"));
            }
            return ResponseEntity.ok(success(issueTokens(claims.userId())));
        } catch (TokenInvalidException ex) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(failure(ErrorCode.BAD_CREDENTIALS.code(), "刷新令牌无效", "error.auth.invalidRefreshToken"));
        }
    }

    private AuthToken issueTokens(long adminId) {
        TokenService.IssuedToken issued = tokenService.issue(
                TokenService.CLIENT_ADMIN, adminId, "ADM-" + adminId, SEED_ROLES, 1);
        AuthToken token = new AuthToken();
        token.setAccessToken(issued.accessToken());
        token.setRefreshToken(issued.refreshToken());
        token.setExpiresIn((int) issued.expiresInSeconds());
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
