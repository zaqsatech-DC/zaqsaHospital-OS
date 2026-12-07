package com.zaqsa.hospital.shared.security;

import com.zaqsa.hospital.shared.config.RedisConfig;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.List;

/**
 * Verifies HS256/HS512 JWTs issued by the auth module and checks Redis blacklist safely.
 */
@Slf4j
@Component
public class JwtTokenValidator {

    private static final String BLACKLIST_PREFIX = "blacklist:";
    private static final String DEV_FALLBACK_SECRET = "local-dev-only-insecure-jwt-secret-change-in-production";

    private final String jwtSecret;
    private final String appEnv;
    private final RedisConfig.SafeRedisOperations redisOperations;
    private SecretKey signingKey;

    public JwtTokenValidator(
            @Value("${jwt.secret:}") String jwtSecret,
            @Value("${app.env:development}") String appEnv,
            RedisConfig.SafeRedisOperations redisOperations) {
        this.jwtSecret = jwtSecret == null ? "" : jwtSecret;
        this.appEnv = appEnv == null ? "development" : appEnv;
        this.redisOperations = redisOperations;
    }

    @PostConstruct
    public void init() {
        boolean isProd = "production".equalsIgnoreCase(appEnv);
        if (isProd && (jwtSecret.isBlank()
                || "super-secret-change-me".equals(jwtSecret)
                || DEV_FALLBACK_SECRET.equals(jwtSecret)
                || jwtSecret.length() < 32)) {
            throw new IllegalStateException(
                    "Fatal: JWT_SECRET environment variable must be set to a strong >=32-char secret in production."
            );
        }
        if (DEV_FALLBACK_SECRET.equals(jwtSecret)) {
            log.warn("Using insecure local-dev fallback JWT_SECRET. Override JWT_SECRET before deploying.");
        }
        if (jwtSecret.getBytes(StandardCharsets.UTF_8).length >= 32) {
            this.signingKey = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
        } else {
            log.warn("JWT_SECRET is missing or shorter than 32 bytes; incoming JWT verification will reject tokens until configured.");
        }
    }

    public Claims parseAndValidateToken(String token) {
        if (signingKey == null) {
            throw new JwtException("JWT signing key is not configured");
        }
        if (isTokenBlacklisted(token)) {
            throw new JwtException("Token has been revoked");
        }
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public boolean isTokenBlacklisted(String token) {
        return redisOperations.hasKey(BLACKLIST_PREFIX + token);
    }

    public void blacklistToken(String token) {
        if (signingKey == null || token == null || token.isBlank()) {
            return;
        }
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(signingKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            Instant expiration = claims.getExpiration() != null ? claims.getExpiration().toInstant() : null;
            if (expiration == null) {
                return;
            }
            Duration remainingTtl = Duration.between(Instant.now(), expiration);
            if (!remainingTtl.isNegative() && !remainingTtl.isZero()) {
                redisOperations.setWithTtl(BLACKLIST_PREFIX + token, "revoked", remainingTtl);
                log.info("AUDIT: Blacklisted JWT for userId={} ttl={}s", claims.getSubject(), remainingTtl.getSeconds());
            }
        } catch (JwtException ex) {
            log.debug("Skipping blacklist for invalid/expired token: {}", ex.getMessage());
        }
    }

    public List<String> extractRoles(Claims claims) {
        Object raw = claims.get("roles");
        if (!(raw instanceof List<?> list)) {
            return Collections.emptyList();
        }
        return list.stream()
                .filter(item -> item != null && !String.valueOf(item).isBlank())
                .map(item -> String.valueOf(item).trim().toUpperCase())
                .toList();
    }

    public Long extractLongClaim(Claims claims, String claimName) {
        Object raw = claims.get(claimName);
        if (raw == null) {
            return null;
        }
        if (raw instanceof Number n) {
            return n.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(raw).trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
