package com.freshbulk.service;

import com.freshbulk.config.JwtProperties;
import com.freshbulk.enums.RoleName;
import com.freshbulk.exception.InvalidTokenException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Issues and verifies HS256 JWT access tokens containing user identity and server session binding (sid).
 */
@Service
public class JwtService {

    public static final String SESSION_ID_CLAIM = "sid";

    private final JwtProperties jwtProperties;
    private final SecretKey signingKey;

    public JwtService(JwtProperties jwtProperties) {
        this.jwtProperties = jwtProperties;
        this.signingKey = Keys.hmacShaKeyFor(jwtProperties.getSecret().getBytes(StandardCharsets.UTF_8));
    }

    public String generateAccessToken(Long userId, String sessionIdentifier, Set<RoleName> roles) {
        if (!StringUtils.hasText(sessionIdentifier)) {
            throw new IllegalArgumentException("Session identifier is required when issuing JWT access token");
        }
        Instant now = Instant.now();
        Instant expiresAt = now.plusSeconds(jwtProperties.getAccessExpirationSeconds());
        List<String> roleNames = roles.stream().map(Enum::name).sorted().toList();

        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(String.valueOf(userId))
                .claim(SESSION_ID_CLAIM, sessionIdentifier)
                .issuer(jwtProperties.getIssuer())
                .audience().add(jwtProperties.getAudience()).and()
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt))
                .claim("roles", roleNames)
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();
    }

    public Long extractAndValidateUserId(String token) {
        Claims claims = parseAndValidateClaims(token);
        try {
            return Long.parseLong(claims.getSubject());
        } catch (NumberFormatException ex) {
            throw new InvalidTokenException("Invalid token subject");
        }
    }

    public String extractSessionIdentifier(Claims claims) {
        String sid = claims.get(SESSION_ID_CLAIM, String.class);
        if (!StringUtils.hasText(sid)) {
            throw new InvalidTokenException("Missing authentication session claim");
        }
        return sid;
    }

    public Claims parseAndValidateClaims(String token) {
        try {
            var jws = Jwts.parser()
                    .verifyWith(signingKey)
                    .requireIssuer(jwtProperties.getIssuer())
                    .requireAudience(jwtProperties.getAudience())
                    .build()
                    .parseSignedClaims(token);

            if (!"HS256".equalsIgnoreCase(jws.getHeader().getAlgorithm())) {
                throw new InvalidTokenException("Unsupported JWT signing algorithm");
            }
            return jws.getPayload();
        } catch (JwtException | IllegalArgumentException ex) {
            throw new InvalidTokenException("Invalid or expired access token");
        }
    }
}
