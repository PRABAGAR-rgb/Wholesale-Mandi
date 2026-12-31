package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.auth.ResendVerificationRequest;
import com.freshbulk.dto.email.VerifyEmailOtpRequest;
import com.freshbulk.exception.InvalidTokenException;
import com.freshbulk.service.EmailVerificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth/email")
@RequiredArgsConstructor
@Tag(name = "Email Verification", description = "Six-digit OTP and token email verification workflows")
public class EmailVerificationController {

    private final EmailVerificationService emailVerificationService;

    @PostMapping("/verify")
    @Operation(summary = "Verify registered email address via 6-digit OTP or verification token")
    public ResponseEntity<ApiResponse<Map<String, Object>>> verifyEmail(
            @Valid @RequestBody VerifyEmailOtpRequest requestDto,
            HttpServletRequest request
    ) {
        EmailVerificationService.VerificationResult result;
        if (StringUtils.hasText(requestDto.getOtp())) {
            if (!StringUtils.hasText(requestDto.getEmail())) {
                throw new InvalidTokenException("Email address is required with OTP verification");
            }
            result = emailVerificationService.verifyEmailOtpWithResult(requestDto.getEmail(), requestDto.getOtp(), request);
        } else if (StringUtils.hasText(requestDto.getToken())) {
            result = emailVerificationService.verifyEmailWithResult(requestDto.getToken(), request);
        } else {
            throw new InvalidTokenException("Either a 6-digit OTP or verification token is required");
        }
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

    @PostMapping("/resend")
    @Operation(summary = "Resend 6-digit verification OTP (60s cooldown + rate limit + anti-enumeration)")
    public ResponseEntity<ApiResponse<Void>> resendVerificationOtp(
            @Valid @RequestBody ResendVerificationRequest requestDto,
            HttpServletRequest request
    ) {
        emailVerificationService.resendVerification(requestDto.getEmail(), request);
        return ResponseEntity.ok(ApiResponse.ok(
                "If an unverified account exists for that email, a fresh verification OTP has been queued.",
                null
        ));
    }
}
