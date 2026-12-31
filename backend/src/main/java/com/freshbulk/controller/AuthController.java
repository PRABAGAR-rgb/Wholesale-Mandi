package com.freshbulk.controller;

import com.freshbulk.config.JwtProperties;
import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.auth.AuthUserDto;
import com.freshbulk.dto.auth.ChangePasswordRequest;
import com.freshbulk.dto.auth.CustomerRegisterRequest;
import com.freshbulk.dto.auth.DeliveryPartnerRegisterRequest;
import com.freshbulk.dto.auth.LoginRequest;
import com.freshbulk.dto.auth.LoginResponse;
import com.freshbulk.dto.auth.RefreshSessionResult;
import com.freshbulk.dto.auth.RegistrationResponse;
import com.freshbulk.dto.auth.ResendVerificationRequest;
import com.freshbulk.dto.auth.SessionDto;
import com.freshbulk.dto.auth.SupplierRegisterRequest;
import com.freshbulk.dto.auth.VerifyEmailRequest;
import com.freshbulk.enums.AccountStatus;
import com.freshbulk.enums.PermissionName;
import com.freshbulk.enums.RoleName;
import com.freshbulk.exception.InvalidTokenException;
import com.freshbulk.security.CustomUserDetails;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.AuthService;
import com.freshbulk.service.AuthSessionService;
import com.freshbulk.service.EmailVerificationService;
import com.freshbulk.service.PasswordResetService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "Tab-independent authentication, JWT refresh rotation, verification, password reset, and session management")
public class AuthController {

    private static final String SESSION_COOKIE_PREFIX = "fb_rt_";

    private final AuthService authService;
    private final AuthSessionService authSessionService;
    private final EmailVerificationService emailVerificationService;
    private final PasswordResetService passwordResetService;
    private final JwtProperties jwtProperties;

    @GetMapping("/csrf")
    @Operation(summary = "Issue CSRF token", description = "Initializes XSRF-TOKEN cookie for cookie-authenticated endpoints.")
    public ResponseEntity<ApiResponse<Map<String, String>>> getCsrfToken(CsrfToken csrfToken) {
        return ResponseEntity.ok(ApiResponse.ok("CSRF token issued", Map.of("token", csrfToken.getToken())));
    }

    @PostMapping("/register/customer")
    @Operation(summary = "Register wholesale customer")
    public ResponseEntity<ApiResponse<RegistrationResponse>> registerCustomer(
            @Valid @RequestBody CustomerRegisterRequest requestDto,
            HttpServletRequest request
    ) {
        RegistrationResponse response = authService.registerCustomer(requestDto, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Customer registration submitted. Please verify your email.", response));
    }

    @PostMapping("/register/supplier")
    @Operation(summary = "Register wholesale supplier")
    public ResponseEntity<ApiResponse<RegistrationResponse>> registerSupplier(
            @Valid @RequestBody SupplierRegisterRequest requestDto,
            HttpServletRequest request
    ) {
        RegistrationResponse response = authService.registerSupplier(requestDto, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Supplier application submitted. Verify email and await admin approval.", response));
    }

    @PostMapping("/register/delivery-partner")
    @Operation(summary = "Register delivery partner")
    public ResponseEntity<ApiResponse<RegistrationResponse>> registerDeliveryPartner(
            @Valid @RequestBody DeliveryPartnerRegisterRequest requestDto,
            HttpServletRequest request
    ) {
        RegistrationResponse response = authService.registerDeliveryPartner(requestDto, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Delivery partner application submitted. Verify email and await admin approval.", response));
    }

    @PostMapping("/login")
    @Operation(summary = "Authenticate user and issue tab-scoped JWT + HttpOnly session refresh cookie")
    public ResponseEntity<ApiResponse<LoginResponse>> login(
            @Valid @RequestBody LoginRequest requestDto,
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        RefreshSessionResult result = authService.login(requestDto, request);
        String sessionId = result.loginResponse().getSessionId();
        addSessionRefreshCookie(response, sessionId, result.rawRefreshToken(), jwtProperties.getRefreshExpirationSeconds());
        return ResponseEntity.ok(ApiResponse.ok("Login successful", result.loginResponse()));
    }

    @PostMapping("/refresh")
    @Operation(summary = "Rotate tab-scoped refresh token and issue a fresh access token")
    public ResponseEntity<ApiResponse<LoginResponse>> refresh(
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        String sessionId = request.getHeader("X-Auth-Session-Id");
        String clientInstanceId = request.getHeader("X-Tab-Instance-Id");
        String rawRefreshToken = extractSessionRefreshCookie(request, sessionId);

        try {
            RefreshSessionResult result = authSessionService.rotateRefreshToken(
                    sessionId,
                    rawRefreshToken,
                    clientInstanceId,
                    request
            );
            addSessionRefreshCookie(response, sessionId, result.rawRefreshToken(), jwtProperties.getRefreshExpirationSeconds());
            return ResponseEntity.ok(ApiResponse.ok("Session refreshed", result.loginResponse()));
        } catch (InvalidTokenException ex) {
            if (StringUtils.hasText(sessionId)
                    && ex.getMessage() != null
                    && !ex.getMessage().contains("binding mismatch")) {
                clearSessionRefreshCookie(response, sessionId);
            }
            throw ex;
        }
    }

    @PostMapping("/logout")
    @Operation(summary = "Revoke only the calling tab's authentication session and clear its cookie")
    public ResponseEntity<ApiResponse<Void>> logout(
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        String sessionId = request.getHeader("X-Auth-Session-Id");
        String clientInstanceId = request.getHeader("X-Tab-Instance-Id");
        String rawRefreshToken = extractSessionRefreshCookie(request, sessionId);

        authSessionService.revokeCurrentSession(sessionId, rawRefreshToken, clientInstanceId, request);
        if (StringUtils.hasText(sessionId)) {
            clearSessionRefreshCookie(response, sessionId);
        }
        return ResponseEntity.ok(ApiResponse.ok("Logged out from this tab successfully", null));
    }

    @PostMapping("/logout-all")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Revoke all active authentication sessions for the authenticated user")
    public ResponseEntity<ApiResponse<Void>> logoutAll(
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        CustomUserDetails current = SecurityUtils.getCurrentUser();
        authSessionService.revokeAllForUser(current.getId(), "USER_LOGOUT_ALL", request);
        if (StringUtils.hasText(current.getCurrentSessionIdentifier())) {
            clearSessionRefreshCookie(response, current.getCurrentSessionIdentifier());
        }
        return ResponseEntity.ok(ApiResponse.ok("All active sessions revoked", null));
    }

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Get current tab-authenticated user identity, roles, permissions, and session ID")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getCurrentSessionUser() {
        CustomUserDetails current = SecurityUtils.getCurrentUser();
        List<RoleName> sortedRoles = current.getRoles().stream()
                .sorted(Comparator.comparing(Enum::name))
                .toList();
        List<PermissionName> sortedPermissions = current.getPermissions().stream()
                .sorted(Comparator.comparing(Enum::name))
                .toList();

        AuthUserDto userDto = AuthUserDto.builder()
                .id(current.getId())
                .fullName(current.getFullName())
                .email(current.getEmail())
                .roles(sortedRoles)
                .permissions(sortedPermissions)
                .accountStatus(current.getAccountStatus())
                .emailVerified(current.isEmailVerified())
                .emailVerifiedAt(current.getEmailVerifiedAt())
                .phoneVerified(true)
                .passwordChangeRequired(current.isPasswordChangeRequired())
                .build();

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("sessionId", current.getCurrentSessionIdentifier());
        payload.put("user", userDto);
        return ResponseEntity.ok(ApiResponse.ok("Current session retrieved", payload));
    }

    @GetMapping("/sessions")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "List active authentication sessions for the current user")
    public ResponseEntity<ApiResponse<List<SessionDto>>> getSessions() {
        CustomUserDetails current = SecurityUtils.getCurrentUser();
        List<SessionDto> sessions = authSessionService.getActiveSessions(
                current.getId(),
                current.getCurrentSessionIdentifier()
        );
        return ResponseEntity.ok(ApiResponse.ok("Active sessions retrieved", sessions));
    }

    @DeleteMapping("/sessions/{id}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Revoke a specific session belonging to the current user")
    public ResponseEntity<ApiResponse<Void>> revokeSession(
            @PathVariable String id,
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        CustomUserDetails current = SecurityUtils.getCurrentUser();
        authSessionService.revokeOwnedSession(id, current.getId(), request);
        if (id.equals(current.getCurrentSessionIdentifier())) {
            clearSessionRefreshCookie(response, id);
        }
        return ResponseEntity.ok(ApiResponse.ok("Session revoked", null));
    }

    @PostMapping("/verify-email")
    @Operation(summary = "Confirm email verification with single-use token")
    public ResponseEntity<ApiResponse<Map<String, Object>>> verifyEmail(
            @Valid @RequestBody VerifyEmailRequest requestDto,
            HttpServletRequest request
    ) {
        EmailVerificationService.VerificationResult result =
                emailVerificationService.verifyEmailWithResult(requestDto.getToken(), request);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("accountStatus", result.accountStatus().name());
        payload.put("emailVerified", result.emailVerified());
        payload.put("alreadyVerified", result.alreadyVerified());
        payload.put("requiresAdminApproval", result.requiresAdminApproval());
        if (result.emailVerifiedAt() != null) {
            payload.put("emailVerifiedAt", result.emailVerifiedAt().toString());
        }
        return ResponseEntity.ok(ApiResponse.ok(result.message(), payload));
    }

    @PostMapping("/resend-verification")
    @Operation(summary = "Resend email verification link (rate-limited, anti-enumeration)")
    public ResponseEntity<ApiResponse<Void>> resendVerification(
            @Valid @RequestBody ResendVerificationRequest requestDto,
            HttpServletRequest request
    ) {
        emailVerificationService.resendVerification(requestDto.getEmail(), request);
        return ResponseEntity.ok(ApiResponse.ok(
                "If an unverified account exists for that email, a verification link has been prepared.",
                null
        ));
    }

    @PostMapping("/change-password")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Change password for authenticated user and revoke existing sessions")
    public ResponseEntity<ApiResponse<Void>> changePassword(
            @Valid @RequestBody ChangePasswordRequest requestDto,
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        CustomUserDetails current = SecurityUtils.getCurrentUser();
        passwordResetService.changePassword(current.getId(), requestDto, request);
        if (StringUtils.hasText(current.getCurrentSessionIdentifier())) {
            clearSessionRefreshCookie(response, current.getCurrentSessionIdentifier());
        }
        return ResponseEntity.ok(ApiResponse.ok("Password changed successfully. Please sign in again.", null));
    }

    private String cookieNameForSession(String sessionId) {
        String safe = sessionId.replaceAll("[^A-Za-z0-9_-]", "");
        return SESSION_COOKIE_PREFIX + safe;
    }

    private void addSessionRefreshCookie(
            HttpServletResponse response,
            String sessionId,
            String rawToken,
            long maxAgeSeconds
    ) {
        JwtProperties.CookieProperties cookieProps = jwtProperties.getCookie();
        ResponseCookie.ResponseCookieBuilder builder = ResponseCookie.from(cookieNameForSession(sessionId), rawToken)
                .httpOnly(true)
                .secure(cookieProps.isSecure())
                .path(cookieProps.getPath())
                .maxAge(maxAgeSeconds)
                .sameSite(cookieProps.getSameSite());

        if (StringUtils.hasText(cookieProps.getDomain())) {
            builder.domain(cookieProps.getDomain().trim());
        }
        response.addHeader(HttpHeaders.SET_COOKIE, builder.build().toString());
    }

    private void clearSessionRefreshCookie(HttpServletResponse response, String sessionId) {
        if (!StringUtils.hasText(sessionId)) {
            return;
        }
        addSessionRefreshCookie(response, sessionId, "", 0L);
    }

    private String extractSessionRefreshCookie(HttpServletRequest request, String sessionId) {
        if (!StringUtils.hasText(sessionId)) {
            return null;
        }
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        String expectedName = cookieNameForSession(sessionId);
        for (Cookie cookie : cookies) {
            if (expectedName.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }
}
