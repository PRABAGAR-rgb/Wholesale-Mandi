package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.auth.SessionDto;
import com.freshbulk.security.CustomUserDetails;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.AuthSessionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Sessions", description = "Tab-scoped and administrative session governance endpoints")
public class SessionController {

    private final AuthSessionService authSessionService;

    @GetMapping("/sessions")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "List active authentication sessions for the current user")
    public ResponseEntity<ApiResponse<List<SessionDto>>> listOwnSessions() {
        CustomUserDetails current = SecurityUtils.getCurrentUser();
        return ResponseEntity.ok(ApiResponse.ok(
                "Active sessions retrieved",
                authSessionService.getActiveSessions(current.getId(), current.getCurrentSessionIdentifier())
        ));
    }

    @DeleteMapping("/sessions/{sessionId}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Revoke an owned active session by sessionIdentifier or numeric ID")
    public ResponseEntity<ApiResponse<Void>> revokeOwnSession(
            @PathVariable String sessionId,
            HttpServletRequest request
    ) {
        authSessionService.revokeOwnedSession(sessionId, SecurityUtils.getCurrentUserId(), request);
        return ResponseEntity.ok(ApiResponse.ok("Session revoked", null));
    }

    @DeleteMapping("/super-admin/sessions/{sessionId}")
    @PreAuthorize("hasRole('SUPER_ADMIN') and hasAuthority('PERM_MANAGE_PLATFORM_SETTINGS')")
    @Operation(summary = "Super Admin administrative revocation of any active session")
    public ResponseEntity<ApiResponse<Void>> adminRevokeSession(
            @PathVariable String sessionId,
            HttpServletRequest request
    ) {
        authSessionService.adminRevokeSession(sessionId, SecurityUtils.getCurrentUserId(), request);
        return ResponseEntity.ok(ApiResponse.ok("Session revoked administratively", null));
    }
}
