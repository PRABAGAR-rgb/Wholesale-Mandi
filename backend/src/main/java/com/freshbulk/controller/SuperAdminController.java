package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.admin.AdminUserDto;
import com.freshbulk.dto.admin.CreateAdminRequest;
import com.freshbulk.dto.admin.DashboardStatsDto;
import com.freshbulk.dto.admin.SecurityAuditLogDto;
import com.freshbulk.dto.admin.UpdateAccountStatusRequest;
import com.freshbulk.enums.SecurityEventType;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.AdminUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
@RequestMapping("/api/v1/super-admin")
@PreAuthorize("hasRole('SUPER_ADMIN')")
@RequiredArgsConstructor
@Tag(name = "Super Admin", description = "Platform governance, administrator management, and security audit logs")
public class SuperAdminController {

    private final AdminUserService adminUserService;

    @GetMapping("/dashboard")
    @Operation(summary = "Get Super Admin platform statistics")
    public ResponseEntity<ApiResponse<DashboardStatsDto>> getDashboard() {
        return ResponseEntity.ok(ApiResponse.ok(
                "Super Admin dashboard statistics retrieved",
                adminUserService.getDashboardStats()
        ));
    }

    @GetMapping("/admins")
    @PreAuthorize("hasRole('SUPER_ADMIN') and hasAuthority('PERM_MANAGE_ADMINS')")
    @Operation(summary = "List administrator accounts")
    public ResponseEntity<ApiResponse<Page<AdminUserDto>>> listAdmins(
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Administrators retrieved",
                adminUserService.listAdmins(pageable)
        ));
    }

    @PostMapping("/admins")
    @PreAuthorize("hasRole('SUPER_ADMIN') and hasAuthority('PERM_MANAGE_ADMINS')")
    @Operation(summary = "Invite a new administrator via single-use activation link")
    public ResponseEntity<ApiResponse<AdminUserDto>> createAdmin(
            @Valid @RequestBody CreateAdminRequest requestDto,
            HttpServletRequest request
    ) {
        AdminUserDto created = adminUserService.createAdminInvitation(
                requestDto, SecurityUtils.getCurrentUserId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Administrator invitation created", created));
    }

    @PatchMapping("/admins/{id}/status")
    @PreAuthorize("hasRole('SUPER_ADMIN') and hasAuthority('PERM_MANAGE_ADMINS')")
    @Operation(summary = "Suspend or reactivate an administrator account")
    public ResponseEntity<ApiResponse<AdminUserDto>> updateAdminStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateAccountStatusRequest requestDto,
            HttpServletRequest request
    ) {
        AdminUserDto updated = adminUserService.updateUserStatus(
                id, requestDto, SecurityUtils.getCurrentUserId(), true, request);
        return ResponseEntity.ok(ApiResponse.ok("Administrator status updated", updated));
    }

    @GetMapping("/audit-logs")
    @PreAuthorize("hasRole('SUPER_ADMIN') and hasAuthority('PERM_VIEW_PLATFORM_REPORTS')")
    @Operation(summary = "Search paginated security audit logs")
    public ResponseEntity<ApiResponse<Page<SecurityAuditLogDto>>> getAuditLogs(
            @RequestParam(required = false) SecurityEventType eventType,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant toDate,
            @PageableDefault(size = 25) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Audit logs retrieved",
                adminUserService.searchAuditLogs(eventType, userId, fromDate, toDate, pageable)
        ));
    }
}
