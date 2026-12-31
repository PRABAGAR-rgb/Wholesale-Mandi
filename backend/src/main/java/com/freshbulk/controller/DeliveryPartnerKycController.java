package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.kyc.KycDtos;
import com.freshbulk.enums.DocumentSide;
import com.freshbulk.enums.KycDocumentType;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.DeliveryPartnerKycService;
import com.freshbulk.service.DrivingLicenceService;
import com.freshbulk.service.KycDocumentService;
import com.freshbulk.service.VehicleDocumentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/delivery-partner/kyc")
@PreAuthorize("hasRole('DELIVERY_PARTNER') and hasAuthority('PERM_VIEW_OWN_KYC')")
@RequiredArgsConstructor
@Tag(name = "Delivery Partner KYC", description = "Self-service KYC documents, driving licence, vehicle RC, and insurance management")
public class DeliveryPartnerKycController {

    private final DeliveryPartnerKycService kycService;
    private final KycDocumentService documentService;
    private final DrivingLicenceService drivingLicenceService;
    private final VehicleDocumentService vehicleDocumentService;

    @GetMapping
    @Operation(summary = "Get complete delivery partner KYC summary, progress, and masked document summaries")
    public ResponseEntity<ApiResponse<KycDtos.DeliveryPartnerKycSummaryDto>> getMyKycSummary() {
        return ResponseEntity.ok(ApiResponse.ok(
                "KYC summary retrieved",
                kycService.getKycSummaryForUser(SecurityUtils.getCurrentUserId())
        ));
    }

    @GetMapping("/documents")
    @Operation(summary = "List active KYC documents uploaded by the authenticated delivery partner")
    public ResponseEntity<ApiResponse<List<KycDtos.KycDocumentDto>>> listOwnDocuments() {
        return ResponseEntity.ok(ApiResponse.ok(
                documentService.listOwnActiveDocuments(SecurityUtils.getCurrentUserId())
        ));
    }

    @PostMapping(value = "/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('PERM_MANAGE_OWN_KYC')")
    @Operation(summary = "Upload a new KYC document (JPG, JPEG, PNG, WEBP, PDF <= 10 MB)")
    public ResponseEntity<ApiResponse<KycDtos.KycDocumentDto>> uploadDocument(
            @RequestParam("documentType") KycDocumentType documentType,
            @RequestParam(value = "documentSide", required = false, defaultValue = "SINGLE") DocumentSide documentSide,
            @RequestParam(value = "documentNumber", required = false) String documentNumber,
            @RequestParam(value = "documentHolderName", required = false) String documentHolderName,
            @RequestParam(value = "issueDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate issueDate,
            @RequestParam(value = "expiryDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate expiryDate,
            @RequestParam("file") MultipartFile file,
            HttpServletRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "KYC document uploaded securely as draft",
                documentService.uploadNewDocument(
                        SecurityUtils.getCurrentUserId(),
                        documentType,
                        documentSide,
                        documentNumber,
                        documentHolderName,
                        issueDate,
                        expiryDate,
                        file,
                        request
                )
        ));
    }

    @PutMapping(value = "/documents/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('PERM_MANAGE_OWN_KYC')")
    @Operation(summary = "Replace an existing KYC document cleanly while preserving version history")
    public ResponseEntity<ApiResponse<KycDtos.KycDocumentDto>> replaceDocument(
            @PathVariable Long id,
            @RequestParam(value = "documentNumber", required = false) String documentNumber,
            @RequestParam(value = "documentHolderName", required = false) String documentHolderName,
            @RequestParam(value = "issueDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate issueDate,
            @RequestParam(value = "expiryDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate expiryDate,
            @RequestParam("file") MultipartFile file,
            HttpServletRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Replacement document saved cleanly",
                documentService.replaceDocumentById(
                        SecurityUtils.getCurrentUserId(),
                        id,
                        documentNumber,
                        documentHolderName,
                        issueDate,
                        expiryDate,
                        file,
                        request
                )
        ));
    }

    @GetMapping("/documents/{id}/preview")
    @Operation(summary = "Preview own confidential KYC document with strict no-cache security headers")
    public ResponseEntity<Resource> previewOwnDocument(
            @PathVariable Long id,
            HttpServletRequest request
    ) {
        KycDocumentService.DocumentPreviewPayload payload = documentService.loadDocumentPreview(
                id,
                SecurityUtils.getCurrentUserId(),
                "DELIVERY_PARTNER",
                false,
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

    @DeleteMapping("/documents/{id}")
    @PreAuthorize("hasAuthority('PERM_MANAGE_OWN_KYC')")
    @Operation(summary = "Remove a draft or rejected own KYC document")
    public ResponseEntity<ApiResponse<Void>> deleteOwnDocument(
            @PathVariable Long id,
            HttpServletRequest request
    ) {
        documentService.deleteOwnDraftDocument(SecurityUtils.getCurrentUserId(), id, request);
        return ResponseEntity.ok(ApiResponse.ok("KYC document removed", null));
    }

    @PostMapping("/submit")
    @PreAuthorize("hasAuthority('PERM_MANAGE_OWN_KYC')")
    @Operation(summary = "Submit uploaded draft KYC documents for administrative review")
    public ResponseEntity<ApiResponse<KycDtos.DeliveryPartnerKycSummaryDto>> submitForVerification(
            HttpServletRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "KYC documents submitted for verification review",
                kycService.submitForVerification(SecurityUtils.getCurrentUserId(), request)
        ));
    }

    @GetMapping("/history")
    @Operation(summary = "View own KYC document verification and submission history")
    public ResponseEntity<ApiResponse<List<KycDtos.KycHistoryItemDto>>> getMyKycHistory() {
        return ResponseEntity.ok(ApiResponse.ok(
                kycService.getKycSummaryForUser(SecurityUtils.getCurrentUserId()).getHistory()
        ));
    }

    @PutMapping("/driving-licence")
    @PreAuthorize("hasAuthority('PERM_MANAGE_OWN_KYC')")
    @Operation(summary = "Save or update structured driving licence metadata")
    public ResponseEntity<ApiResponse<KycDtos.DrivingLicenceDto>> saveDrivingLicence(
            @Valid @RequestBody KycDtos.DrivingLicenceUpdateRequest req
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Driving licence details updated",
                drivingLicenceService.upsertForUser(SecurityUtils.getCurrentUserId(), req)
        ));
    }

    @PutMapping("/vehicle-insurance")
    @PreAuthorize("hasAuthority('PERM_MANAGE_OWN_KYC')")
    @Operation(summary = "Save or update structured vehicle insurance policy metadata")
    public ResponseEntity<ApiResponse<KycDtos.VehicleInsuranceDto>> saveVehicleInsurance(
            @Valid @RequestBody KycDtos.VehicleInsuranceUpdateRequest req
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Vehicle insurance details updated",
                vehicleDocumentService.upsertInsuranceForUser(SecurityUtils.getCurrentUserId(), req)
        ));
    }

    @PutMapping("/vehicle-profile")
    @PreAuthorize("hasAuthority('PERM_MANAGE_OWN_KYC')")
    @Operation(summary = "Update extended delivery vehicle & RC details while preserving partner approval status")
    public ResponseEntity<ApiResponse<KycDtos.VehicleProfileExtendedDto>> saveVehicleProfile(
            @Valid @RequestBody KycDtos.VehicleProfileUpdateRequest req
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Vehicle RC profile updated",
                vehicleDocumentService.updateVehicleProfileForUser(SecurityUtils.getCurrentUserId(), req)
        ));
    }
}
