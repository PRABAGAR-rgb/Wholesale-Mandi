package com.freshbulk.controller;

import com.freshbulk.config.JwtProperties;
import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.auth.ChangePasswordRequest;
import com.freshbulk.dto.email.NotificationPreferenceDto;
import com.freshbulk.dto.email.UpdateNotificationPreferenceRequest;
import com.freshbulk.security.CustomUserDetails;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.NotificationPreferenceService;
import com.freshbulk.service.PasswordResetService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/account")
@PreAuthorize("isAuthenticated()")
@RequiredArgsConstructor
@Tag(name = "Account Settings & Notification Preferences", description = "Manage user email notification preferences and password")
public class AccountPreferenceController {

    private final NotificationPreferenceService preferenceService;
    private final PasswordResetService passwordResetService;
    private final JwtProperties jwtProperties;

    @GetMapping("/notification-preferences")
    @Operation(summary = "Get current user's email notification preferences")
    public ResponseEntity<ApiResponse<NotificationPreferenceDto>> getPreferences() {
        return ResponseEntity.ok(ApiResponse.ok(
                "Notification preferences retrieved",
                preferenceService.getPreferences(SecurityUtils.getCurrentUserId())
        ));
    }

    @PatchMapping("/notification-preferences")
    @Operation(summary = "Update current user's email notification preferences")
    public ResponseEntity<ApiResponse<NotificationPreferenceDto>> updatePreferences(
            @Valid @RequestBody UpdateNotificationPreferenceRequest requestDto,
            HttpServletRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Notification preferences updated",
                preferenceService.updatePreferences(SecurityUtils.getCurrentUserId(), requestDto, request)
        ));
    }

    @PostMapping("/change-password")
    @Operation(summary = "Change password for current user, notify by email, and revoke all active sessions")
    public ResponseEntity<ApiResponse<Void>> changePassword(
            @Valid @RequestBody ChangePasswordRequest requestDto,
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        CustomUserDetails current = SecurityUtils.getCurrentUser();
        passwordResetService.changePassword(current.getId(), requestDto, request);
        if (StringUtils.hasText(current.getCurrentSessionIdentifier())) {
            String safeSid = current.getCurrentSessionIdentifier().replaceAll("[^A-Za-z0-9_-]", "");
            JwtProperties.CookieProperties cookieProps = jwtProperties.getCookie();
            ResponseCookie cleared = ResponseCookie.from("fb_rt_" + safeSid, "")
                    .httpOnly(true)
                    .secure(cookieProps.isSecure())
                    .path(cookieProps.getPath())
                    .maxAge(0)
                    .sameSite(cookieProps.getSameSite())
                    .build();
            response.addHeader(HttpHeaders.SET_COOKIE, cleared.toString());
        }
        return ResponseEntity.ok(ApiResponse.ok("Password changed successfully. Please sign in again.", null));
    }
}
