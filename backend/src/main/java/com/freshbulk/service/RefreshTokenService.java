package com.freshbulk.service;

import com.freshbulk.config.JwtProperties;
import com.freshbulk.dto.auth.LoginResponse;
import com.freshbulk.dto.auth.RefreshSessionResult;
import com.freshbulk.dto.auth.SessionDto;
import com.freshbulk.entity.RefreshToken;
import com.freshbulk.entity.User;
import com.freshbulk.enums.AccountStatus;
import com.freshbulk.enums.RoleName;
import com.freshbulk.enums.SecurityEventStatus;
import com.freshbulk.enums.SecurityEventType;
import com.freshbulk.exception.InvalidTokenException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.mapper.DtoMapper;
import com.freshbulk.repository.AuthSessionRepository;
import com.freshbulk.repository.RefreshTokenRepository;
import com.freshbulk.repository.UserRepository;
import com.freshbulk.util.TokenHashUtils;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Manages opaque refresh tokens with rotation, token-family reuse detection,
 * concurrent-flight protection, and per-user session revocation.
 */
@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private static final long CONCURRENT_REFRESH_GRACE_SECONDS = 5L;

    private final RefreshTokenRepository refreshTokenRepository;
    private final AuthSessionRepository authSessionRepository;
    private final UserRepository userRepository;
    private final JwtService jwtService;
    private final JwtProperties jwtProperties;
    private final SecurityAuditService auditService;

    @Transactional
    public String issueRefreshToken(User user, String familyId) {
        String rawToken = TokenHashUtils.generateOpaqueToken(48);
        String tokenHash = TokenHashUtils.sha256Hex(rawToken);
        Instant now = Instant.now();

        RefreshToken entity = new RefreshToken();
        entity.setUser(user);
        entity.setTokenHash(tokenHash);
        entity.setTokenFamilyId(StringUtils.hasText(familyId) ? familyId : UUID.randomUUID().toString());
        entity.setExpiresAt(now.plusSeconds(jwtProperties.getRefreshExpirationSeconds()));
        entity.setLastUsedAt(now);
        refreshTokenRepository.save(entity);

        return rawToken;
    }

    @Transactional(noRollbackFor = InvalidTokenException.class)
    public RefreshSessionResult rotateRefreshToken(String rawRefreshToken, HttpServletRequest request) {
        if (!StringUtils.hasText(rawRefreshToken)) {
            throw new InvalidTokenException("Refresh token cookie is missing");
        }

        String tokenHash = TokenHashUtils.sha256Hex(rawRefreshToken);
        RefreshToken existing = refreshTokenRepository.findWithLockByTokenHash(tokenHash)
                .orElseThrow(() -> new InvalidTokenException("Invalid refresh token"));

        Instant now = Instant.now();
        User user = userRepository.findByIdWithRoles(existing.getUser().getId())
                .orElseThrow(() -> new InvalidTokenException("User account no longer exists"));

        if (existing.getRevokedAt() != null) {
            boolean withinGraceWindow = existing.getReplacedByToken() != null
                    && existing.getRevokedAt().plusSeconds(CONCURRENT_REFRESH_GRACE_SECONDS).isAfter(now);
            if (withinGraceWindow) {
                throw new InvalidTokenException("Refresh token already rotated in a concurrent request");
            }

            // Replay / reuse detected: revoke the entire token family
            refreshTokenRepository.revokeFamily(existing.getTokenFamilyId(), now);
            auditService.recordEventInNewTransaction(
                    user,
                    SecurityEventType.REFRESH_TOKEN_REUSE_DETECTED,
                    SecurityEventStatus.BLOCKED,
                    request,
                    "Revoked refresh token family " + existing.getTokenFamilyId()
            );
            throw new InvalidTokenException("Refresh token reuse detected. Please log in again.");
        }

        if (existing.getExpiresAt().isBefore(now)) {
            existing.setRevokedAt(now);
            refreshTokenRepository.save(existing);
            throw new InvalidTokenException("Refresh token has expired");
        }

        if (user.getAccountStatus() != AccountStatus.ACTIVE) {
            refreshTokenRepository.revokeAllForUser(user.getId(), now);
            throw new InvalidTokenException("Account is not active");
        }

        // Rotate token inside the same family
        String newRawToken = TokenHashUtils.generateOpaqueToken(48);
        RefreshToken replacement = new RefreshToken();
        replacement.setUser(user);
        replacement.setTokenHash(TokenHashUtils.sha256Hex(newRawToken));
        replacement.setTokenFamilyId(existing.getTokenFamilyId());
        replacement.setExpiresAt(now.plusSeconds(jwtProperties.getRefreshExpirationSeconds()));
        replacement.setLastUsedAt(now);
        replacement = refreshTokenRepository.save(replacement);

        existing.setRevokedAt(now);
        existing.setLastUsedAt(now);
        existing.setReplacedByToken(replacement);
        refreshTokenRepository.save(existing);

        List<RoleName> roles = DtoMapper.extractSortedRoles(user);
        String accessToken = jwtService.generateAccessToken(user.getId(), existing.getTokenFamilyId(), Set.copyOf(roles));

        auditService.recordEvent(
                user,
                SecurityEventType.TOKEN_REFRESHED,
                SecurityEventStatus.SUCCESS,
                request,
                "Rotated refresh token in family " + existing.getTokenFamilyId()
        );

        LoginResponse response = LoginResponse.builder()
                .accessToken(accessToken)
                .tokenType("Bearer")
                .expiresIn(jwtProperties.getAccessExpirationSeconds())
                .user(DtoMapper.toAuthUserDto(user, roles))
                .build();

        return new RefreshSessionResult(response, newRawToken);
    }

    @Transactional
    public void revokeByRawToken(String rawRefreshToken, HttpServletRequest request) {
        if (!StringUtils.hasText(rawRefreshToken)) {
            return;
        }
        String hash = TokenHashUtils.sha256Hex(rawRefreshToken);
        refreshTokenRepository.findByTokenHash(hash).ifPresent(token -> {
            Instant now = Instant.now();
            if (token.getRevokedAt() == null) {
                refreshTokenRepository.revokeFamily(token.getTokenFamilyId(), now);
            }
            auditService.recordEvent(
                    token.getUser(),
                    SecurityEventType.LOGOUT,
                    SecurityEventStatus.SUCCESS,
                    request,
                    "Logged out session family " + token.getTokenFamilyId()
            );
        });
    }

    @Transactional
    public int revokeAllForUser(Long userId) {
        Instant now = Instant.now();
        int legacyCount = refreshTokenRepository.revokeAllForUser(userId, now);
        int sessionCount = authSessionRepository.revokeAllActiveForUser(userId, now, "SECURITY_REVOCATION");
        return Math.max(legacyCount, sessionCount);
    }

    @Transactional(readOnly = true)
    public List<SessionDto> getActiveSessions(Long userId) {
        return refreshTokenRepository
                .findByUserIdAndRevokedAtIsNullAndExpiresAtAfterOrderByCreatedAtDesc(userId, Instant.now())
                .stream()
                .map(DtoMapper::toSessionDto)
                .toList();
    }

    @Transactional
    public void revokeSession(Long sessionId, Long userId, HttpServletRequest request) {
        RefreshToken token = refreshTokenRepository.findByIdAndUserId(sessionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Session not found"));
        Instant now = Instant.now();
        refreshTokenRepository.revokeFamily(token.getTokenFamilyId(), now);
        auditService.recordEvent(
                token.getUser(),
                SecurityEventType.SESSION_REVOKED,
                SecurityEventStatus.SUCCESS,
                request,
                "Revoked session " + sessionId
        );
    }
}
