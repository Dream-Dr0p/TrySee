package com.vt.infrastructure.security;

import com.vt.application.port.TokenInvalidException;
import com.vt.application.port.TokenService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * JWT 签发与解析。两端使用同一密钥，靠 audience 区分 user / admin。
 */
@Component
public class JwtCodec implements TokenService {

    private static final String CLAIM_TYPE = "typ";
    private static final String CLAIM_PUBLIC_ID = "pid";
    private static final String CLAIM_ROLES = "roles";
    private static final String CLAIM_TOKEN_VERSION = "tv";

    private static final String TYPE_ACCESS = "access";
    private static final String TYPE_REFRESH = "refresh";

    private final SecretKey key;
    private final Duration accessTtl;
    private final Duration refreshTtl;

    public JwtCodec(@Value("${app.jwt.secret}") String secret,
                    @Value("${app.jwt.access-ttl:PT2H}") Duration accessTtl,
                    @Value("${app.jwt.refresh-ttl:P14D}") Duration refreshTtl) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.accessTtl = accessTtl;
        this.refreshTtl = refreshTtl;
    }

    @Override
    public IssuedToken issue(String clientType, long userId, String publicId, Set<String> roles, int tokenVersion) {
        return new IssuedToken(
                issue(clientType, publicId, userId, roles, tokenVersion, TYPE_ACCESS, accessTtl),
                issue(clientType, publicId, userId, roles, tokenVersion, TYPE_REFRESH, refreshTtl),
                accessTtl.toSeconds());
    }

    @Override
    public Claims parse(String token) {
        try {
            io.jsonwebtoken.Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            return new Claims(
                    Long.parseLong(claims.getSubject()),
                    claims.get(CLAIM_PUBLIC_ID, String.class),
                    claims.getAudience().stream().findFirst().orElse(""),
                    roles(claims),
                    tokenVersion(claims),
                    TYPE_REFRESH.equals(claims.get(CLAIM_TYPE, String.class)));
        } catch (ExpiredJwtException ex) {
            throw new TokenInvalidException(true, ex);
        } catch (JwtException | IllegalArgumentException ex) {
            throw new TokenInvalidException(false, ex);
        }
    }

    private Set<String> roles(io.jsonwebtoken.Claims claims) {
        Object raw = claims.get(CLAIM_ROLES);
        if (raw instanceof List<?> list) {
            return Set.copyOf(list.stream().map(String::valueOf).toList());
        }
        return Set.of();
    }

    private int tokenVersion(io.jsonwebtoken.Claims claims) {
        Integer value = claims.get(CLAIM_TOKEN_VERSION, Integer.class);
        return value == null ? 0 : value;
    }

    private String issue(String clientType, String publicId, long id, Set<String> roles,
                         int tokenVersion, String type, Duration ttl) {
        Instant now = Instant.now();
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(Long.toString(id))
                .audience().add(clientType).and()
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(ttl)))
                .claim(CLAIM_TYPE, type)
                .claim(CLAIM_PUBLIC_ID, publicId)
                .claim(CLAIM_ROLES, List.copyOf(roles))
                .claim(CLAIM_TOKEN_VERSION, tokenVersion)
                .signWith(key)
                .compact();
    }
}
