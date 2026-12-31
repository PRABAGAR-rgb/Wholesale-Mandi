package com.freshbulk.service;

import com.freshbulk.config.JwtProperties;
import com.freshbulk.dto.auth.LoginResponse;
import com.freshbulk.dto.auth.RefreshSessionResult;
import com.freshbulk.dto.auth.SessionDto;
import com.freshbulk.entity.AuthSession;
import com.freshbulk.entity.User;
import com.freshbulk.enums.AccountStatus;
import com.freshbulk.enums.AuthSessionStatus;
import com.freshbulk.enums.PermissionName;
import com.freshbulk.enums.RoleName;
import com.freshbulk.enums.SecurityEventStatus;
import com.freshbulk.enums.SecurityEventType;
import com.freshbulk.exception.InvalidTokenException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.mapper.DtoMapper;
import com.freshbulk.repository.AuthSessionRepository;
import com.freshbulk.repository.DeliveryPartnerProfileRepository;
import com.freshbulk.repository.SupplierProfileRepository;
import com.freshbulk.repository.UserRepository;
import com.freshbulk.util.ClientRequestUtils;
import com.freshbulk.util.TokenHashUtils;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Manages independent, tab-bound server authentication sessions backed by {@code auth_sessions}.
 */
@Service
@RequiredArgsConstructor
public class AuthSessionService {

    public record CreatedSession(AuthSession session, String rawRefreshToken) {
    }

    private final AuthSessionRepository authSessionRepository;
    private final UserRepository userRepository;
    private final SupplierProfileRepository supplierProfileRepository;
    private final DeliveryPartnerProfileRepository deliveryPartnerProfileRepository;
    private final PermissionService permissionService;
    private final JwtService jwtService;
    private final JwtProperties jwtProperties;
    private final SecurityAuditService auditService;

    @Transactional
    public CreatedSession createSession(User user, String clientInstanceId, HttpServletRequest request) {
        String resolvedInstanceId = StringUtils.hasText(clientInstanceId)
                ? clientInstanceId.trim()
                : UUID.randomUUID().toString();
        String sessionIdentifier = UUID.randomUUID().toString();
        String rawRefreshToken = TokenHashUtils.generateOpaqueToken(48);
        String tokenHash = TokenHashUtils.sha256Hex(rawRefreshToken);
        String familyId = UUID.randomUUID().toString();
        Instant now = Instant.now();

        String userAgent = request != null ? request.getHeader("User-Agent") : null;
        AuthSession session = new AuthSession();
        session.setUser(user);
        session.setSessionIdentifier(sessionIdentifier);
        session.setClientInstanceId(resolvedInstanceId);
        session.setRefreshTokenHash(tokenHash);
        session.setTokenFamilyId(familyId);
        session.setBrowserLabel(parseBrowserLabel(userAgent));
        session.setDeviceSummary(parseDeviceSummary(userAgent));
        session.setIpAddress(request != null ? ClientRequestUtils.extractClientIp(request) : null);
        session.setLastActivityAt(now);
        session.setExpiresAt(now.plusSeconds(jwtProperties.getRefreshExpirationSeconds()));
        session.setStatus(AuthSessionStatus.ACTIVE);
        session = authSessionRepository.save(session);

        auditService.recordEvent(
                user,
                SecurityEventType.SESSION_CREATED,
                SecurityEventStatus.SUCCESS,
                request,
                "Created session " + abbreviateId(sessionIdentifier)
        );

        return new CreatedSession(session, rawRefreshToken);
    }

    @Transactional(readOnly = true)
    public void validateActiveSessionForJwt(
            String sessionIdentifier,
            Long expectedUserId,
            String headerSessionId,
            String headerTabInstanceId,
            HttpServletRequest request
    ) {
        AuthSession session = authSessionRepository.findBySessionIdentifierWithUser(sessionIdentifier)
                .orElseThrow(() -> new InvalidTokenException("Authentication session does not exist"));

        Instant now = Instant.now();
        if (session.getStatus() != AuthSessionStatus.ACTIVE || session.getRevokedAt() != null) {
            throw new InvalidTokenException("Authentication session has been revoked");
        }
        if (session.getExpiresAt().isBefore(now)) {
            throw new InvalidTokenException("Authentication session has expired");
        }
        if (!session.getUser().getId().equals(expectedUserId)) {
            auditService.recordEventInNewTransaction(
                    session.getUser(),
                    SecurityEventType.SESSION_SUBSTITUTION_BLOCKED,
                    SecurityEventStatus.BLOCKED,
                    request,
                    "Blocked mismatched user/session JWT binding for sid=" + abbreviateId(sessionIdentifier)
            );
            throw new InvalidTokenException("Session ownership mismatch");
        }
        if (StringUtils.hasText(headerSessionId) && !sessionIdentifier.equals(headerSessionId.trim())) {
            auditService.recordEventInNewTransaction(
                    session.getUser(),
                    SecurityEventType.SESSION_SUBSTITUTION_BLOCKED,
                    SecurityEventStatus.BLOCKED,
                    request,
                    "Blocked header X-Auth-Session-Id substitution attempt"
            );
            throw new InvalidTokenException("Session identifier mismatch");
        }
        if (StringUtils.hasText(headerTabInstanceId)
                && !session.getClientInstanceId().equals(headerTabInstanceId.trim())) {
            auditService.recordEventInNewTransaction(
                    session.getUser(),
                    SecurityEventType.SESSION_SUBSTITUTION_BLOCKED,
                    SecurityEventStatus.BLOCKED,
                    request,
                    "Blocked mismatched browser tab instance binding for sid=" + abbreviateId(sessionIdentifier)
            );
            throw new InvalidTokenException("Tab session mismatch");
        }
    }

    @Transactional(noRollbackFor = InvalidTokenException.class)
    public RefreshSessionResult rotateRefreshToken(
            String sessionIdentifier,
            String rawRefreshToken,
            String clientInstanceId,
            HttpServletRequest request
    ) {
        if (!StringUtils.hasText(sessionIdentifier) || !StringUtils.hasText(rawRefreshToken)) {
            throw new InvalidTokenException("Session identifier or refresh credential is missing");
        }

        AuthSession session = authSessionRepository.findWithLockBySessionIdentifier(sessionIdentifier.trim())
                .orElseThrow(() -> new InvalidTokenException("Invalid authentication session"));

        User user = userRepository.findByIdWithRoles(session.getUser().getId())
                .orElseThrow(() -> new InvalidTokenException("User account no longer exists"));

        if (!StringUtils.hasText(clientInstanceId)
                || !session.getClientInstanceId().equals(clientInstanceId.trim())) {
            auditService.recordEventInNewTransaction(
                    user,
                    SecurityEventType.SESSION_SUBSTITUTION_BLOCKED,
                    SecurityEventStatus.BLOCKED,
                    request,
                    "Blocked cross-tab refresh attempt for sid=" + abbreviateId(sessionIdentifier)
            );
            throw new InvalidTokenException("Session binding mismatch. Refresh denied.");
        }

        Instant now = Instant.now();
        if (session.getStatus() != AuthSessionStatus.ACTIVE || session.getRevokedAt() != null) {
            throw new InvalidTokenException("Session is no longer active");
        }

        if (session.getExpiresAt().isBefore(now)) {
            session.setStatus(AuthSessionStatus.EXPIRED);
            session.setRevokedAt(now);
            session.setRevocationReason("EXPIRED");
            authSessionRepository.save(session);
            throw new InvalidTokenException("Authentication session has expired");
        }

        String presentedHash = TokenHashUtils.sha256Hex(rawRefreshToken);
        if (session.getPreviousRefreshTokenHash() != null
                && session.getPreviousRefreshTokenHash().equals(presentedHash)) {
            session.setStatus(AuthSessionStatus.COMPROMISED);
            session.setRevokedAt(now);
            session.setRevocationReason("REFRESH_TOKEN_REPLAY");
            authSessionRepository.save(session);
            auditService.recordEventInNewTransaction(
                    user,
                    SecurityEventType.REFRESH_TOKEN_REUSE_DETECTED,
                    SecurityEventStatus.BLOCKED,
                    request,
                    "Revoked compromised session " + abbreviateId(sessionIdentifier) + " after refresh token replay"
            );
            throw new InvalidTokenException("Refresh token reuse detected. Session revoked.");
        }

        if (!session.getRefreshTokenHash().equals(presentedHash)) {
            throw new InvalidTokenException("Invalid refresh token credential");
        }

        if (user.getAccountStatus() != AccountStatus.ACTIVE) {
            session.setStatus(AuthSessionStatus.REVOKED);
            session.setRevokedAt(now);
            session.setRevocationReason("ACCOUNT_NOT_ACTIVE");
            authSessionRepository.save(session);
            throw new InvalidTokenException("Account is not active");
        }

        String newRawRefreshToken = TokenHashUtils.generateOpaqueToken(48);
        session.setPreviousRefreshTokenHash(session.getRefreshTokenHash());
        session.setRefreshTokenHash(TokenHashUtils.sha256Hex(newRawRefreshToken));
        session.setReplacedAt(now);
        session.setLastActivityAt(now);
        session.setExpiresAt(now.plusSeconds(jwtProperties.getRefreshExpirationSeconds()));
        authSessionRepository.save(session);

        List<RoleName> roles = DtoMapper.extractSortedRoles(user);
        List<PermissionName> permissions = resolveSortedPermissions(user, roles);
        String accessToken = jwtService.generateAccessToken(
                user.getId(),
                session.getSessionIdentifier(),
                Set.copyOf(roles)
        );

        auditService.recordEvent(
                user,
                SecurityEventType.TOKEN_REFRESHED,
                SecurityEventStatus.SUCCESS,
                request,
                "Rotated refresh token for session " + abbreviateId(sessionIdentifier)
        );

        LoginResponse response = LoginResponse.builder()
                .accessToken(accessToken)
                .tokenType("Bearer")
                .expiresIn(jwtProperties.getAccessExpirationSeconds())
                .sessionId(session.getSessionIdentifier())
                .user(DtoMapper.toAuthUserDto(user, roles, permissions))
                .build();

        return new RefreshSessionResult(response, newRawRefreshToken);
    }

    @Transactional
    public void revokeCurrentSession(
            String sessionIdentifier,
            String rawRefreshToken,
            String clientInstanceId,
            HttpServletRequest request
    ) {
        if (!StringUtils.hasText(sessionIdentifier)) {
            return;
        }
        authSessionRepository.findBySessionIdentifierWithUser(sessionIdentifier.trim()).ifPresent(session -> {
            String presentedHash = StringUtils.hasText(rawRefreshToken)
                    ? TokenHashUtils.sha256Hex(rawRefreshToken)
                    : null;
            boolean instanceMatches = StringUtils.hasText(clientInstanceId)
                    && session.getClientInstanceId().equals(clientInstanceId.trim());
            boolean tokenMatches = presentedHash != null
                    && session.getRefreshTokenHash().equals(presentedHash);

            if (!instanceMatches && !tokenMatches) {
                auditService.recordEventInNewTransaction(
                        session.getUser(),
                        SecurityEventType.SESSION_SUBSTITUTION_BLOCKED,
                        SecurityEventStatus.BLOCKED,
                        request,
                        "Blocked unauthorized logout target for sid=" + abbreviateId(sessionIdentifier)
                );
                throw new InvalidTokenException("Cannot revoke an unowned session");
            }

            Instant now = Instant.now();
            if (session.getStatus() == AuthSessionStatus.ACTIVE) {
                session.setStatus(AuthSessionStatus.REVOKED);
                session.setRevokedAt(now);
                session.setRevocationReason("USER_TAB_LOGOUT");
                authSessionRepository.save(session);
            }
            auditService.recordEvent(
                    session.getUser(),
                    SecurityEventType.LOGOUT,
                    SecurityEventStatus.SUCCESS,
                    request,
                    "Logged out session " + abbreviateId(session.getSessionIdentifier())
            );
        });
    }

    @Transactional
    public int revokeAllForUser(Long userId, String reason, HttpServletRequest request) {
        int count = authSessionRepository.revokeAllActiveForUser(
                userId,
                Instant.now(),
                StringUtils.hasText(reason) ? reason : "LOGOUT_ALL"
        );
        userRepository.findById(userId).ifPresent(user -> auditService.recordEvent(
                user,
                SecurityEventType.LOGOUT_ALL,
                SecurityEventStatus.SUCCESS,
                request,
                "Revoked all active sessions (" + count + ")"
        ));
        return count;
    }

    @Transactional(readOnly = true)
    public List<SessionDto> getActiveSessions(Long userId, String currentSessionIdentifier) {
        return authSessionRepository
                .findByUserIdAndStatusAndExpiresAtAfterOrderByLastActivityAtDesc(
                        userId,
                        AuthSessionStatus.ACTIVE,
                        Instant.now()
                )
                .stream()
                .map(session -> DtoMapper.toSessionDto(session, currentSessionIdentifier))
                .toList();
    }

    @Transactional
    public void revokeOwnedSession(String sessionIdOrDbId, Long userId, HttpServletRequest request) {
        AuthSession session = resolveOwnedSession(sessionIdOrDbId, userId);
        Instant now = Instant.now();
        if (session.getStatus() == AuthSessionStatus.ACTIVE) {
            session.setStatus(AuthSessionStatus.REVOKED);
            session.setRevokedAt(now);
            session.setRevocationReason("USER_SESSION_REVOKED");
            authSessionRepository.save(session);
        }
        auditService.recordEvent(
                session.getUser(),
                SecurityEventType.SESSION_REVOKED,
                SecurityEventStatus.SUCCESS,
                request,
                "Revoked session " + abbreviateId(session.getSessionIdentifier())
        );
    }

    @Transactional
    public void adminRevokeSession(String sessionIdentifier, Long adminUserId, HttpServletRequest request) {
        AuthSession session = authSessionRepository.findBySessionIdentifierWithUser(sessionIdentifier)
                .orElseThrow(() -> new ResourceNotFoundException("Authentication session not found"));
        Instant now = Instant.now();
        if (session.getStatus() == AuthSessionStatus.ACTIVE) {
            session.setStatus(AuthSessionStatus.REVOKED);
            session.setRevokedAt(now);
            session.setRevocationReason("ADMIN_REVOKED_BY_" + adminUserId);
            authSessionRepository.save(session);
        }
        auditService.recordEvent(
                session.getUser(),
                SecurityEventType.SESSION_REVOKED,
                SecurityEventStatus.SUCCESS,
                request,
                "Admin " + adminUserId + " revoked session " + abbreviateId(session.getSessionIdentifier())
        );
    }

    public List<PermissionName> resolveSortedPermissions(User user, List<RoleName> roles) {
        boolean supplierApproved = roles.contains(RoleName.SUPPLIER)
                && supplierProfileRepository.findByUserId(user.getId())
                .map(sp -> sp.getVerificationStatus() == com.freshbulk.enums.VerificationStatus.APPROVED)
                .orElse(false);
        boolean deliveryApproved = roles.contains(RoleName.DELIVERY_PARTNER)
                && deliveryPartnerProfileRepository.findByUserId(user.getId())
                .map(dp -> dp.getVerificationStatus() == com.freshbulk.enums.VerificationStatus.APPROVED)
                .orElse(false);
        Set<PermissionName> granted = permissionService.resolvePermissionsForUser(
                roles,
                user.getAccountStatus(),
                supplierApproved,
                deliveryApproved
        );
        return permissionService.toSortedList(granted);
    }

    private AuthSession resolveOwnedSession(String sessionIdOrDbId, Long userId) {
        if (!StringUtils.hasText(sessionIdOrDbId)) {
            throw new ResourceNotFoundException("Session not found");
        }
        String trimmed = sessionIdOrDbId.trim();
        var byIdentifier = authSessionRepository.findBySessionIdentifierAndUserId(trimmed, userId);
        if (byIdentifier.isPresent()) {
            return byIdentifier.get();
        }
        try {
            long numericId = Long.parseLong(trimmed);
            return authSessionRepository.findByIdAndUserId(numericId, userId)
                    .orElseThrow(() -> new ResourceNotFoundException("Session not found"));
        } catch (NumberFormatException ex) {
            throw new ResourceNotFoundException("Session not found");
        }
    }

    private String parseBrowserLabel(String userAgent) {
        if (!StringUtils.hasText(userAgent)) {
            return "HTTP Client";
        }
        String ua = userAgent.toLowerCase(Locale.ROOT);
        if (ua.contains("edg/")) return "Microsoft Edge";
        if (ua.contains("opr/") || ua.contains("opera")) return "Opera";
        if (ua.contains("chrome/") && !ua.contains("edg/")) return "Google Chrome";
        if (ua.contains("firefox/")) return "Mozilla Firefox";
        if (ua.contains("safari/") && !ua.contains("chrome/")) return "Safari";
        return "Web Browser";
    }

    private String parseDeviceSummary(String userAgent) {
        if (!StringUtils.hasText(userAgent)) {
            return "Unspecified OS";
        }
        String ua = userAgent.toLowerCase(Locale.ROOT);
        if (ua.contains("windows")) return "Windows Desktop";
        if (ua.contains("android")) return "Android Device";
        if (ua.contains("iphone") || ua.contains("ipad")) return "iOS Device";
        if (ua.contains("mac os")) return "macOS";
        if (ua.contains("linux")) return "Linux";
        return "Browser Session";
    }

    private String abbreviateId(String id) {
        if (id == null) return "none";
        return id.length() <= 8 ? id : id.substring(0, 8) + "...";
    }
}
