package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.kyc.KycDtos;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.DeliveryPartnerKycService;
import com.freshbulk.service.DocumentExpiryService;
import com.freshbulk.service.DocumentVerificationService;
import com.freshbulk.service.KycDocumentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
@Tag(name = "Admin KYC Verification", description = "Authorized Admin and Super Admin delivery partner KYC review, expiry monitoring, and policy management")
public class AdminKycController {

    private final DocumentVerificationService verificationService;
    private final DeliveryPartnerKycService kycService;
    private final KycDocumentService documentService;
    private final DocumentExpiryService expiryService;

    @GetMapping("/delivery-partners/kyc/stats")
    @PreAuthorize("hasAuthority('PERM_VIEW_KYC_DOCUMENTS')")
    @Operation(summary = "Get KYC verification KPI counts")
    public ResponseEntity<ApiResponse<KycDtos.AdminKycDashboardStatsDto>> getKycDashboardStats() {
        return ResponseEntity.ok(ApiResponse.ok(verificationService.getDashboardStats()));
    }

    @GetMapping("/delivery-partners/kyc")
    @PreAuthorize("hasAuthority('PERM_VIEW_KYC_DOCUMENTS')")
    @Operation(summary = "Search and filter delivery partner KYC summaries")
    public ResponseEntity<ApiResponse<PagedResponse<KycDtos.AdminKycRowDto>>> listPartnerKyc(
            @RequestParam(required = false, defaultValue = "ALL") String filter,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(verificationService.listPartnerKycRows(filter, search, page, size)));
    }

    @GetMapping("/delivery-partners/{id}/kyc")
    @PreAuthorize("hasAuthority('PERM_VIEW_KYC_DOCUMENTS')")
    @Operation(summary = "Inspect full masked KYC dossier for a specific delivery partner profile ID")
    public ResponseEntity<ApiResponse<KycDtos.DeliveryPartnerKycSummaryDto>> getPartnerKycDossier(
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(ApiResponse.ok(kycService.getKycSummaryForPartnerId(id)));
    }

    @GetMapping("/delivery-partners/{id}/kyc/history")
    @PreAuthorize("hasAuthority('PERM_VIEW_KYC_DOCUMENTS')")
    @Operation(summary = "Get verification audit history for a specific delivery partner")
    public ResponseEntity<ApiResponse<List<KycDtos.KycHistoryItemDto>>> getPartnerKycHistory(
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(ApiResponse.ok(kycService.getHistoryForPartner(id)));
    }

    @GetMapping("/kyc/documents/{id}/preview")
    @PreAuthorize("hasAuthority('PERM_VIEW_KYC_DOCUMENTS')")
    @Operation(summary = "Preview a confidential delivery partner KYC document cleanly with no-store headers")
    public ResponseEntity<Resource> previewDocumentAsReviewer(
            @PathVariable Long id,
            HttpServletRequest request
    ) {
        KycDocumentService.DocumentPreviewPayload payload = documentService.loadDocumentPreview(
                id,
                SecurityUtils.getCurrentUserId(),
                "REVIEWER",
                true,
                request
        );
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(payload.contentType()))
                .cacheControl(CacheControl.noStore().mustRevalidate())
                .header(HttpHeaders.PRAGMA, "no-cache")
                .header(HttpHeaders.EXPIRES, "0")
                .header("X-Content-Type-Options", "nosniff")
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(payload.filename()).build().toString()
                )
                .body(new ByteArrayResource(payload.bytes()));
    }

    @PostMapping("/kyc/documents/{id}/approve")
    @PreAuthorize("hasAuthority('PERM_APPROVE_KYC_DOCUMENTS')")
    @Operation(summary = "Approve an individual delivery partner KYC document")
    public ResponseEntity<ApiResponse<KycDtos.KycDocumentDto>> approveDocument(
            @PathVariable Long id,
            @RequestBody(required = false) KycDtos.DocumentReviewDecisionRequest req,
            HttpServletRequest httpRequest
    ) {
        String notes = req != null ? req.getReviewerNotes() : null;
        return ResponseEntity.ok(ApiResponse.ok(
                "KYC document approved",
                verificationService.approveDocument(id, SecurityUtils.getCurrentUserId(), notes, httpRequest)
        ));
    }

    @PostMapping("/kyc/documents/{id}/reject")
    @PreAuthorize("hasAuthority('PERM_REJECT_KYC_DOCUMENTS')")
    @Operation(summary = "Reject an individual delivery partner KYC document with mandatory reason")
    public ResponseEntity<ApiResponse<KycDtos.KycDocumentDto>> rejectDocument(
            @PathVariable Long id,
            @Valid @RequestBody KycDtos.DocumentReviewDecisionRequest req,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "KYC document rejected",
                verificationService.rejectDocument(
                        id,
                        SecurityUtils.getCurrentUserId(),
                        req.getReason(),
                        req.getReviewerNotes(),
                        false,
                        httpRequest
                )
        ));
    }

    @PostMapping("/kyc/documents/{id}/request-replacement")
    @PreAuthorize("hasAuthority('PERM_REJECT_KYC_DOCUMENTS')")
    @Operation(summary = "Request document replacement with mandatory reason")
    public ResponseEntity<ApiResponse<KycDtos.KycDocumentDto>> requestReplacement(
            @PathVariable Long id,
            @Valid @RequestBody KycDtos.DocumentReviewDecisionRequest req,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Replacement requested cleanly",
                verificationService.rejectDocument(
                        id,
                        SecurityUtils.getCurrentUserId(),
                        req.getReason(),
                        req.getReviewerNotes(),
                        true,
                        httpRequest
                )
        ));
    }

    @GetMapping("/kyc/expiring-documents")
    @PreAuthorize("hasAuthority('PERM_VIEW_KYC_DOCUMENTS')")
    @Operation(summary = "List active expiring or expired KYC documents within configurable days")
    public ResponseEntity<ApiResponse<List<KycDtos.KycDocumentDto>>> listExpiringDocuments(
            @RequestParam(defaultValue = "30") int withinDays
    ) {
        return ResponseEntity.ok(ApiResponse.ok(verificationService.listExpiringOrExpiredDocuments(withinDays)));
    }

    @GetMapping("/kyc/policy")
    @PreAuthorize("hasAuthority('PERM_VIEW_KYC_DOCUMENTS')")
    @Operation(summary = "Get current KYC policy configuration")
    public ResponseEntity<ApiResponse<KycDtos.KycPolicyDto>> getPolicy() {
        return ResponseEntity.ok(ApiResponse.ok(verificationService.getPolicy()));
    }

    @PutMapping("/kyc/policy")
    @PreAuthorize("hasAuthority('PERM_MANAGE_KYC_POLICIES')")
    @Operation(summary = "Update KYC policy rules and retention settings (Super Admin only)")
    public ResponseEntity<ApiResponse<KycDtos.KycPolicyDto>> updatePolicy(
            @Valid @RequestBody KycDtos.KycPolicyUpdateRequest req,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "KYC policy settings updated",
                verificationService.updatePolicy(SecurityUtils.getCurrentUserId(), req, httpRequest)
        ));
    }

    @GetMapping("/kyc/audit-logs")
    @PreAuthorize("hasAuthority('PERM_VIEW_KYC_AUDIT_LOGS')")
    @Operation(summary = "View sanitized KYC document access and review audit logs (Super Admin only)")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getAuditLogs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(verificationService.getKycAuditLogs(page, size)));
    }

    @PostMapping("/kyc/run-expiry-check")
    @PreAuthorize("hasAuthority('PERM_REVIEW_KYC_DOCUMENTS')")
    @Operation(summary = "Run immediate KYC document expiry & reminder check")
    public ResponseEntity<ApiResponse<Map<String, Integer>>> runExpiryCheckNow() {
        int processed = expiryService.checkExpiringDocuments();
        int purged = expiryService.purgeExpiredRetentionDocuments();
        return ResponseEntity.ok(ApiResponse.ok(
                "Expiry sweep completed",
                Map.of("processedCount", processed, "purgedCount", purged)
        ));
    }
}
