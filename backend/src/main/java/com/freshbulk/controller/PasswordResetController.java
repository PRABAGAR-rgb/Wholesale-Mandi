package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.auth.ForgotPasswordRequest;
import com.freshbulk.dto.auth.ResetPasswordRequest;
import com.freshbulk.dto.email.AcceptInvitationRequest;
import com.freshbulk.dto.email.VerifyResetOtpRequest;
import com.freshbulk.service.PasswordResetService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Password Reset & Admin Activation", description = "Three-step OTP password reset and administrator invitation acceptance")
public class PasswordResetController {

    private final PasswordResetService passwordResetService;

    @PostMapping("/forgot-password")
    @Operation(summary = "Request a 6-digit password reset OTP (rate-limited, anti-enumeration)")
    public ResponseEntity<ApiResponse<Void>> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest requestDto,
            HttpServletRequest request
    ) {
        passwordResetService.requestPasswordReset(requestDto.getEmail(), request);
        return ResponseEntity.ok(ApiResponse.ok(
                "If an eligible account exists for this email address, password reset instructions will be sent.",
                null
        ));
    }

    @PostMapping("/verify-reset-otp")
    @Operation(summary = "Verify password reset OTP and issue a short-lived single-use reset authorization token")
    public ResponseEntity<ApiResponse<Map<String, String>>> verifyResetOtp(
            @Valid @RequestBody VerifyResetOtpRequest requestDto,
            HttpServletRequest request
    ) {
        String resetToken = passwordResetService.verifyResetOtp(requestDto.getEmail(), requestDto.getOtp(), request);
        return ResponseEntity.ok(ApiResponse.ok(
                "Reset OTP verified. You may now choose a new password.",
                Map.of("resetToken", resetToken)
        ));
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Complete password reset or invited administrator activation using single-use reset token")
    public ResponseEntity<ApiResponse<Void>> resetPassword(
            @Valid @RequestBody ResetPasswordRequest requestDto,
            HttpServletRequest request
    ) {
        passwordResetService.resetPassword(requestDto, request);
        return ResponseEntity.ok(ApiResponse.ok("Password updated successfully. Please sign in.", null));
    }

    @GetMapping("/invitation/validate")
    @Operation(summary = "Validate a single-use administrator invitation token")
    public ResponseEntity<ApiResponse<Map<String, String>>> validateInvitation(@RequestParam String token) {
        String maskedEmail = passwordResetService.validateInvitationToken(token);
        return ResponseEntity.ok(ApiResponse.ok(
                "Invitation token is valid",
                Map.of("maskedEmail", maskedEmail)
        ));
    }

    @PostMapping("/invitation/accept")
    @Operation(summary = "Accept administrator invitation by setting a personal password")
    public ResponseEntity<ApiResponse<Void>> acceptInvitation(
            @Valid @RequestBody AcceptInvitationRequest requestDto,
            HttpServletRequest request
    ) {
        passwordResetService.acceptInvitation(requestDto, request);
        return ResponseEntity.ok(ApiResponse.ok("Administrator account activated. Please sign in.", null));
    }
}
