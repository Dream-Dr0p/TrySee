package com.vt.web.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vt.infrastructure.security.JwtCodec;
import com.vt.web.common.ErrorCode;
import com.vt.web.common.ErrorResponses;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * JWT 认证过滤器。每个过滤器链按自己的端类型构造，aud 不匹配直接 403（红线 §3-4）。
 *
 * <p>无 Authorization 头时不做拦截，交由链上的 authorizeHttpRequests 决定是否 401。</p>
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtCodec jwtCodec;
    private final ObjectMapper objectMapper;
    private final String expectedClientType;

    public JwtAuthenticationFilter(JwtCodec jwtCodec, ObjectMapper objectMapper, String expectedClientType) {
        this.jwtCodec = jwtCodec;
        this.objectMapper = objectMapper;
        this.expectedClientType = expectedClientType;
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
            Claims claims = jwtCodec.parse(token);
            if (jwtCodec.isRefreshToken(claims)) {
                ErrorResponses.write(response, objectMapper, HttpStatus.UNAUTHORIZED.value(), ErrorCode.UNAUTHORIZED);
                return;
            }
            if (!expectedClientType.equals(jwtCodec.clientType(claims))) {
                ErrorResponses.write(response, objectMapper, HttpStatus.FORBIDDEN.value(), ErrorCode.CLIENT_TYPE_MISMATCH);
                return;
            }
            AuthPrincipal principal = new AuthPrincipal(
                    jwtCodec.publicId(claims),
                    Long.parseLong(claims.getSubject()),
                    jwtCodec.clientType(claims),
                    jwtCodec.roles(claims));

            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(principal, null, principal.authorities());
            authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContextHolder.getContext().setAuthentication(authentication);
        } catch (ExpiredJwtException ex) {
            ErrorResponses.write(response, objectMapper, HttpStatus.UNAUTHORIZED.value(), ErrorCode.TOKEN_EXPIRED);
            return;
        } catch (JwtException | IllegalArgumentException ex) {
            ErrorResponses.write(response, objectMapper, HttpStatus.UNAUTHORIZED.value(), ErrorCode.UNAUTHORIZED);
            return;
        }
        filterChain.doFilter(request, response);
    }
}
