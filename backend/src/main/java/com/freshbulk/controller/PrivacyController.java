package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.PrivacyService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class PrivacyController {

    private final PrivacyService privacyService;

    @Data
    public static class SubmitPrivacyRequest {
        @NotBlank
        private String requestType;
        private String reason;
    }

    @Data
    public static class ProcessPrivacyRequest {
        @NotBlank
        private String status;
        private String resolutionNotes;
    }

    @GetMapping("/account/privacy/export-data")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Map<String, Object>>> exportMyData() {
        return ResponseEntity.ok(ApiResponse.ok(privacyService.exportUserPersonalData(SecurityUtils.getCurrentUserId())));
    }

    @GetMapping("/account/privacy/requests")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> myRequests() {
        return ResponseEntity.ok(ApiResponse.ok(privacyService.getMyRequests(SecurityUtils.getCurrentUserId())));
    }

    @PostMapping("/account/privacy/requests")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Map<String, Object>>> submit(@RequestBody SubmitPrivacyRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Privacy request submitted",
                privacyService.submitRequest(SecurityUtils.getCurrentUserId(), req.getRequestType(), req.getReason())));
    }

    @GetMapping("/admin/privacy-requests")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and (hasAuthority('PERM_MANAGE_USERS') or hasRole('SUPER_ADMIN'))")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> listAdmin() {
        return ResponseEntity.ok(ApiResponse.ok(privacyService.getAllRequestsAdmin()));
    }

    @PostMapping("/admin/privacy-requests/{id}/process")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and (hasAuthority('PERM_MANAGE_USERS') or hasRole('SUPER_ADMIN'))")
    public ResponseEntity<ApiResponse<Map<String, Object>>> process(
            @PathVariable Long id,
            @RequestBody ProcessPrivacyRequest req,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Privacy request updated",
                privacyService.processRequestAdmin(id, req.getStatus(), req.getResolutionNotes(),
                        SecurityUtils.getCurrentUserId(), httpRequest)));
    }
}
