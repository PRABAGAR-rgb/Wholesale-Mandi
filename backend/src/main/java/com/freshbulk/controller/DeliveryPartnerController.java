package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.phase8.DeliveryPhase8Dtos;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.CodSettlementService;
import com.freshbulk.service.DeliveryAssignmentService;
import com.freshbulk.service.DeliveryOtpService;
import com.freshbulk.service.DeliveryTrackingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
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

@RestController
@RequestMapping("/api/v1/delivery-partner")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('ROLE_DELIVERY_APPROVED')")
@Tag(name = "Delivery Partner Operations", description = "Partner assignments, status workflow, live GPS updates, OTP verification, and COD collections")
public class DeliveryPartnerController {

    private final DeliveryAssignmentService deliveryAssignmentService;
    private final DeliveryTrackingService trackingService;
    private final DeliveryOtpService deliveryOtpService;
    private final CodSettlementService codSettlementService;

    @GetMapping("/profile")
    @PreAuthorize("hasAuthority('PERM_UPDATE_ASSIGNED_DELIVERY')")
    @Operation(summary = "Get authenticated delivery partner operational profile")
    public ResponseEntity<ApiResponse<DeliveryPhase8Dtos.DeliveryPartnerSummaryDto>> getMyProfile() {
        return ResponseEntity.ok(ApiResponse.ok(deliveryAssignmentService.getMyPartnerProfile(SecurityUtils.getCurrentUserId())));
    }

    @PutMapping("/profile")
    @PreAuthorize("hasAuthority('PERM_UPDATE_ASSIGNED_DELIVERY')")
    @Operation(summary = "Update delivery partner availability status, service area, or vehicle details")
    public ResponseEntity<ApiResponse<DeliveryPhase8Dtos.DeliveryPartnerSummaryDto>> updateMyProfile(
            @Valid @RequestBody DeliveryPhase8Dtos.UpdatePartnerOperationalRequest req
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Partner availability updated",
                deliveryAssignmentService.updatePartnerProfile(null, SecurityUtils.getCurrentUserId(), false, req)
        ));
    }

    @GetMapping("/deliveries")
    @PreAuthorize("hasAuthority('PERM_UPDATE_ASSIGNED_DELIVERY')")
    @Operation(summary = "List deliveries assigned to the authenticated delivery partner")
    public ResponseEntity<ApiResponse<PagedResponse<DeliveryPhase8Dtos.DeliveryDto>>> myDeliveries(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                deliveryAssignmentService.listPartnerDeliveries(SecurityUtils.getCurrentUserId(), page, size)
        ));
    }

    @GetMapping("/deliveries/{id}")
    @PreAuthorize("hasAuthority('PERM_UPDATE_ASSIGNED_DELIVERY')")
    @Operation(summary = "Inspect details of an assigned delivery")
    public ResponseEntity<ApiResponse<DeliveryPhase8Dtos.DeliveryDto>> getAssignedDelivery(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(
                deliveryAssignmentService.getDeliveryDetails(id, SecurityUtils.getCurrentUserId(), false)
        ));
    }

    @PostMapping("/deliveries/{id}/status")
    @PreAuthorize("hasAuthority('PERM_UPDATE_ASSIGNED_DELIVERY')")
    @Operation(summary = "Advance assigned delivery workflow status")
    public ResponseEntity<ApiResponse<DeliveryPhase8Dtos.DeliveryDto>> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody DeliveryPhase8Dtos.UpdateDeliveryStatusRequest req,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Delivery status updated",
                deliveryAssignmentService.updatePartnerDeliveryStatus(id, SecurityUtils.getCurrentUserId(), req, httpRequest)
        ));
    }

    @PostMapping("/deliveries/{id}/location")
    @PreAuthorize("hasAuthority('PERM_SUBMIT_DELIVERY_LOCATION')")
    @Operation(summary = "Submit partner browser geolocation coordinates for an active delivery")
    public ResponseEntity<ApiResponse<DeliveryPhase8Dtos.DeliveryLocationDto>> submitLocation(
            @PathVariable Long id,
            @Valid @RequestBody DeliveryPhase8Dtos.LocationSubmissionRequest req
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Location updated",
                trackingService.submitPartnerLocation(id, SecurityUtils.getCurrentUserId(), req)
        ));
    }

    @PostMapping("/deliveries/{id}/verify-otp")
    @PreAuthorize("hasAuthority('PERM_VERIFY_DELIVERY_OTP')")
    @Operation(summary = "Verify customer Delivery Confirmation OTP and complete delivery")
    public ResponseEntity<ApiResponse<DeliveryPhase8Dtos.DeliveryDto>> verifyDeliveryOtp(
            @PathVariable Long id,
            @Valid @RequestBody DeliveryPhase8Dtos.VerifyDeliveryOtpRequest req,
            HttpServletRequest httpRequest
    ) {
        deliveryOtpService.verifyOtpAndCompleteDelivery(
                id,
                SecurityUtils.getCurrentUserId(),
                req.getOtp(),
                req.getRecipientName(),
                req.getAcknowledgementNote(),
                httpRequest
        );
        return ResponseEntity.ok(ApiResponse.ok(
                "Delivery OTP verified and shipment delivered",
                deliveryAssignmentService.getDeliveryDetails(id, SecurityUtils.getCurrentUserId(), false)
        ));
    }

    @PostMapping("/deliveries/{id}/collect-cod")
    @PreAuthorize("hasAuthority('PERM_RECORD_COD_COLLECTION')")
    @Operation(summary = "Record COD payment collection for an assigned Cash-on-Delivery order")
    public ResponseEntity<ApiResponse<DeliveryPhase8Dtos.CodCollectionDto>> recordCodCollection(
            @PathVariable Long id,
            @Valid @RequestBody DeliveryPhase8Dtos.RecordCodCollectionRequest req,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "COD payment collected successfully",
                codSettlementService.recordCodCollection(id, SecurityUtils.getCurrentUserId(), req, httpRequest)
        ));
    }

    @GetMapping("/cod-collections")
    @PreAuthorize("hasAuthority('PERM_RECORD_COD_COLLECTION')")
    @Operation(summary = "List COD collections recorded by this delivery partner")
    public ResponseEntity<ApiResponse<PagedResponse<DeliveryPhase8Dtos.CodCollectionDto>>> myCodCollections(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                codSettlementService.listPartnerCollections(SecurityUtils.getCurrentUserId(), page, size)
        ));
    }

    @GetMapping("/cod-settlements")
    @PreAuthorize("hasAuthority('PERM_RECORD_COD_COLLECTION')")
    @Operation(summary = "List COD settlements verified for this delivery partner")
    public ResponseEntity<ApiResponse<PagedResponse<DeliveryPhase8Dtos.CodSettlementDto>>> myCodSettlements(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                codSettlementService.listPartnerSettlements(SecurityUtils.getCurrentUserId(), page, size)
        ));
    }
}
