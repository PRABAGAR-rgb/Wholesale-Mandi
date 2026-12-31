package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.email.EmailLogDto;
import com.freshbulk.dto.email.EmailServiceStatusDto;
import com.freshbulk.dto.email.EmailStatisticsDto;
import com.freshbulk.dto.email.SendTestEmailRequest;
import com.freshbulk.enums.EmailStatus;
import com.freshbulk.enums.EmailType;
import com.freshbulk.security.CustomUserDetails;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.EmailAdminService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/super-admin/email")
@PreAuthorize("hasRole('SUPER_ADMIN')")
@RequiredArgsConstructor
@Tag(name = "Super Admin Email Service", description = "Email health, statistics, sanitized logs, test dispatch, and retry management")
public class EmailAdminController {

    private final EmailAdminService emailAdminService;

    @GetMapping("/status")
    @PreAuthorize("hasRole('SUPER_ADMIN') and hasAuthority('PERM_VIEW_PLATFORM_REPORTS')")
    @Operation(summary = "Get sanitized SMTP & mail configuration status")
    public ResponseEntity<ApiResponse<EmailServiceStatusDto>> getStatus(
            @RequestParam(defaultValue = "false") boolean testConnection
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Email service status retrieved",
                emailAdminService.getStatus(testConnection)
        ));
    }

    @PostMapping("/test-connection")
    @PreAuthorize("hasRole('SUPER_ADMIN') and hasAuthority('PERM_MANAGE_PLATFORM_SETTINGS')")
    @Operation(summary = "Execute live JavaMailSender SMTP handshake test without sending an email")
    public ResponseEntity<ApiResponse<EmailServiceStatusDto>> testSmtpConnection() {
        return ResponseEntity.ok(ApiResponse.ok(
                "SMTP connection test completed",
                emailAdminService.getStatus(true)
        ));
    }

    @GetMapping("/statistics")
    @PreAuthorize("hasRole('SUPER_ADMIN') and hasAuthority('PERM_VIEW_PLATFORM_REPORTS')")
    @Operation(summary = "Get real database-backed email delivery statistics")
    public ResponseEntity<ApiResponse<EmailStatisticsDto>> getStatistics() {
        return ResponseEntity.ok(ApiResponse.ok("Email statistics retrieved", emailAdminService.getStatistics()));
    }

    @GetMapping("/logs")
    @PreAuthorize("hasRole('SUPER_ADMIN') and hasAuthority('PERM_VIEW_PLATFORM_REPORTS')")
    @Operation(summary = "Search paginated sanitized email delivery logs")
    public ResponseEntity<ApiResponse<Page<EmailLogDto>>> getLogs(
            @RequestParam(required = false) EmailStatus status,
            @RequestParam(required = false) EmailType emailType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant toDate,
            @RequestParam(required = false) String search,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Email logs retrieved",
                emailAdminService.searchLogs(status, emailType, fromDate, toDate, search, pageable)
        ));
    }

    @PostMapping("/test")
    @PreAuthorize("hasRole('SUPER_ADMIN') and hasAuthority('PERM_MANAGE_PLATFORM_SETTINGS')")
    @Operation(summary = "Send an authorized non-sensitive test email to an allowed recipient")
    public ResponseEntity<ApiResponse<Map<String, Object>>> sendTestEmail(
            @Valid @RequestBody SendTestEmailRequest requestDto,
            HttpServletRequest request
    ) {
        CustomUserDetails current = SecurityUtils.getCurrentUser();
        Map<String, Object> result = emailAdminService.sendTestEmail(
                requestDto, current.getId(), current.getEmail(), request);
        return ResponseEntity.ok(ApiResponse.ok(String.valueOf(result.get("message")), result));
    }

    @PostMapping("/logs/{id}/retry")
    @PreAuthorize("hasRole('SUPER_ADMIN') and hasAuthority('PERM_MANAGE_PLATFORM_SETTINGS')")
    @Operation(summary = "Manually retry an eligible failed non-OTP email job")
    public ResponseEntity<ApiResponse<EmailLogDto>> retryEmailLog(
            @PathVariable Long id,
            HttpServletRequest request
    ) {
        EmailLogDto updated = emailAdminService.retryLog(id, SecurityUtils.getCurrentUserId(), request);
        return ResponseEntity.ok(ApiResponse.ok("Retry executed", updated));
    }
}
