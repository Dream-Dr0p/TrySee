package com.vt.web.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vt.application.port.TokenInvalidException;
import com.vt.application.port.TokenService;
import com.vt.application.port.TokenVersionReader;
import com.vt.web.common.ErrorCode;
import com.vt.web.common.ErrorResponses;
import org.springframework.http.HttpStatus;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * JWT 认证过滤器。每个过滤器链按自己的端类型构造，aud 不匹配直接 403。
 *
 * <p>用户链额外比对 token_version：退出登录后旧 token 立即失效。</p>
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final TokenService tokenService;
    private final ObjectMapper objectMapper;
    private final String expectedClientType;
    private final TokenVersionReader tokenVersionReader;

    public JwtAuthenticationFilter(TokenService tokenService, ObjectMapper objectMapper,
                                   String expectedClientType, TokenVersionReader tokenVersionReader) {
        this.tokenService = tokenService;
        this.objectMapper = objectMapper;
        this.expectedClientType = expectedClientType;
        this.tokenVersionReader = tokenVersionReader;
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain filterChain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = header.substring(BEARER_PREFIX.length()).trim();
        try {
            TokenService.Claims claims = tokenService.parse(token);
            if (claims.refresh()) {
                ErrorResponses.write(response, objectMapper, HttpStatus.UNAUTHORIZED.value(), ErrorCode.UNAUTHORIZED);
                return;
            }
            if (!expectedClientType.equals(claims.clientType())) {
                ErrorResponses.write(response, objectMapper, HttpStatus.FORBIDDEN.value(), ErrorCode.CLIENT_TYPE_MISMATCH);
                return;
            }
            if (tokenVersionReader != null
                    && tokenVersionReader.currentVersion(claims.userId()) != claims.tokenVersion()) {
                ErrorResponses.write(response, objectMapper, HttpStatus.UNAUTHORIZED.value(), ErrorCode.UNAUTHORIZED);
                return;
            }

            AuthPrincipal principal = new AuthPrincipal(
                    claims.publicId(), claims.userId(), claims.clientType(), claims.roles());
            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(principal, null, principal.authorities());
            authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContextHolder.getContext().setAuthentication(authentication);
        } catch (TokenInvalidException ex) {
            ErrorResponses.write(response, objectMapper, HttpStatus.UNAUTHORIZED.value(),
                    ex.expired() ? ErrorCode.TOKEN_EXPIRED : ErrorCode.UNAUTHORIZED);
            return;
        }
        filterChain.doFilter(request, response);
    }
}
