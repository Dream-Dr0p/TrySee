package com.vt.web.user;

import com.vt.application.user.AuthResult;
import com.vt.application.user.UserAuthService;
import com.vt.web.api.UserAuthApi;
import com.vt.web.common.ErrorCode;
import com.vt.web.common.TraceIdFilter;
import com.vt.web.dto.AuthToken;
import com.vt.web.dto.AuthTokenResponse;
import com.vt.web.dto.PlainResponse;
import com.vt.web.dto.RefreshTokenRequest;
import com.vt.web.dto.UserLoginRequest;
import com.vt.web.security.AuthPrincipal;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户端认证：登录即注册、刷新、退出登录。
 */
@RestController
public class UserAuthController implements UserAuthApi {

    private final UserAuthService userAuthService;

    public UserAuthController(UserAuthService userAuthService) {
        this.userAuthService = userAuthService;
    }

    @Override
    public ResponseEntity<AuthTokenResponse> userLogin(UserLoginRequest request) {
        AuthResult result = userAuthService.login(request.getPhone(), request.getCode());
        return ResponseEntity.ok(tokenResponse(result));
    }

    @Override
    public ResponseEntity<AuthTokenResponse> userRefresh(RefreshTokenRequest request) {
        AuthResult result = userAuthService.refresh(request.getRefreshToken());
        return ResponseEntity.ok(tokenResponse(result));
    }

    @Override
    public ResponseEntity<PlainResponse> userLogout() {
        userAuthService.logout(currentPrincipal().id());
        PlainResponse response = new PlainResponse();
        response.setCode(ErrorCode.OK.code());
        response.setMessage(ErrorCode.OK.defaultMessage());
        response.setTraceId(TraceIdFilter.current());
        return ResponseEntity.ok(response);
    }

    private AuthTokenResponse tokenResponse(AuthResult result) {
        AuthToken token = new AuthToken();
        token.setAccessToken(result.accessToken());
        token.setRefreshToken(result.refreshToken());
        token.setExpiresIn((int) result.expiresInSeconds());
        token.setProfileCompleted(result.profileCompleted());

        AuthTokenResponse response = new AuthTokenResponse();
        response.setCode(ErrorCode.OK.code());
        response.setMessage(ErrorCode.OK.defaultMessage());
        response.setTraceId(TraceIdFilter.current());
        response.setData(token);
        return response;
    }

    static AuthPrincipal currentPrincipal() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthPrincipal principal)) {
            throw new com.vt.web.common.BizException(ErrorCode.UNAUTHORIZED);
        }
        return principal;
    }
}
