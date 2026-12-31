package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.TotpMfaService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/account/mfa")
@RequiredArgsConstructor
public class MfaController {

    private final TotpMfaService mfaService;

    @Data
    public static class CodePayload {
        @NotBlank
        private String code;
    }

    @GetMapping("/status")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Map<String, Object>>> status() {
        return ResponseEntity.ok(ApiResponse.ok(mfaService.getStatus(SecurityUtils.getCurrentUserId())));
    }

    @PostMapping("/enroll")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> enroll() {
        return ResponseEntity.ok(ApiResponse.ok("TOTP enrollment initialized",
                mfaService.startEnrollment(SecurityUtils.getCurrentUserId())));
    }

    @PostMapping("/confirm")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> confirm(
            @RequestBody CodePayload payload,
            HttpServletRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok("TOTP MFA enabled",
                mfaService.confirmEnrollment(SecurityUtils.getCurrentUserId(), payload.getCode(), request)));
    }

    @PostMapping("/verify")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Map<String, Object>>> verify(@RequestBody CodePayload payload) {
        boolean ok = mfaService.verifyChallenge(SecurityUtils.getCurrentUserId(), payload.getCode());
        if (!ok) {
            throw new BadRequestException("Invalid MFA code or recovery code");
        }
        return ResponseEntity.ok(ApiResponse.ok(Map.of("verified", true)));
    }

    @PostMapping("/disable")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> disable(
            @RequestBody CodePayload payload,
            HttpServletRequest request
    ) {
        mfaService.disableMfa(SecurityUtils.getCurrentUserId(), payload.getCode(), request);
        return ResponseEntity.ok(ApiResponse.ok("TOTP MFA disabled", Map.of("mfaEnabled", false)));
    }
}
