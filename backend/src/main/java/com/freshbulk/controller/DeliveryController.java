package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.delivery.DeliverySlotDto;
import com.freshbulk.dto.delivery.DeliveryZoneDto;
import com.freshbulk.dto.delivery.ServiceabilityResponse;
import com.freshbulk.dto.phase8.DeliveryPhase8Dtos;
import com.freshbulk.enums.DeliveryStatus;
import com.freshbulk.enums.VerificationStatus;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.DeliveryAssignmentService;
import com.freshbulk.service.DeliveryChargeService;
import com.freshbulk.service.DeliveryOtpService;
import com.freshbulk.service.DeliveryServiceabilityService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Delivery Dispatch & Charges", description = "Public delivery charges/serviceability and admin delivery dispatch operations")
public class DeliveryController {

    private final DeliveryServiceabilityService serviceabilityService;
    private final DeliveryChargeService deliveryChargeService;
    private final DeliveryAssignmentService deliveryAssignmentService;
    private final DeliveryOtpService deliveryOtpService;

    @GetMapping("/delivery/zones")
    @Operation(summary = "List active delivery zones")
    public ResponseEntity<ApiResponse<List<DeliveryZoneDto>>> getPublicZones() {
        return ResponseEntity.ok(ApiResponse.ok(serviceabilityService.listZones(false)));
    }

    @GetMapping("/delivery/slots")
    @Operation(summary = "List available delivery slots for a date")
    public ResponseEntity<ApiResponse<List<DeliverySlotDto>>> getPublicSlots(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate deliveryDate
    ) {
        return ResponseEntity.ok(ApiResponse.ok(serviceabilityService.getAvailableSlotsForDate(deliveryDate)));
    }

    @PostMapping("/delivery/check-serviceability")
    @Operation(summary = "Check PIN code serviceability and delivery dates")
    public ResponseEntity<ApiResponse<ServiceabilityResponse>> checkServiceability(
            @RequestBody Map<String, Object> body
    ) {
        String postalCode = body.get("postalCode") != null ? String.valueOf(body.get("postalCode")) : "";
        BigDecimal subtotal = body.get("subtotal") != null ? new BigDecimal(String.valueOf(body.get("subtotal"))) : BigDecimal.ZERO;
        LocalDate date = body.get("deliveryDate") != null ? LocalDate.parse(String.valueOf(body.get("deliveryDate"))) : null;
        return ResponseEntity.ok(ApiResponse.ok(serviceabilityService.checkServiceability(postalCode, subtotal, date)));
    }

    @PostMapping("/delivery/calculate-charge")
    @Operation(summary = "Calculate wholesale delivery fee by zone, weight, distance, and free threshold")
    public ResponseEntity<ApiResponse<DeliveryPhase8Dtos.DeliveryChargeCalculationDto>> calculateCharge(
            @Valid @RequestBody DeliveryPhase8Dtos.CalculateChargeRequest req
    ) {
        return ResponseEntity.ok(ApiResponse.ok(deliveryChargeService.calculateCharge(req)));
    }

    @GetMapping("/admin/deliveries")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and hasAuthority('PERM_ASSIGN_DELIVERIES')")
    @Operation(summary = "Search and filter all deliveries")
    public ResponseEntity<ApiResponse<PagedResponse<DeliveryPhase8Dtos.DeliveryDto>>> adminDeliveries(
            @RequestParam(required = false) DeliveryStatus status,
            @RequestParam(required = false) Long partnerId,
            @RequestParam(defaultValue = "false") boolean unassignedOnly,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                deliveryAssignmentService.searchAdminDeliveries(status, partnerId, unassignedOnly, search, page, size)
        ));
    }

    @GetMapping("/admin/deliveries/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and hasAuthority('PERM_ASSIGN_DELIVERIES')")
    @Operation(summary = "Get full delivery details and status history")
    public ResponseEntity<ApiResponse<DeliveryPhase8Dtos.DeliveryDto>> getAdminDelivery(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(
                deliveryAssignmentService.getDeliveryDetails(id, SecurityUtils.getCurrentUserId(), true)
        ));
    }

    @PostMapping("/admin/deliveries/order/{orderId}/create")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and hasAuthority('PERM_ASSIGN_DELIVERIES')")
    @Operation(summary = "Initialize delivery dispatch record for an order")
    public ResponseEntity<ApiResponse<DeliveryPhase8Dtos.DeliveryDto>> createForOrder(@PathVariable Long orderId) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Delivery dispatch ready",
                deliveryAssignmentService.createOrGetForOrder(orderId, SecurityUtils.getCurrentUserId())
        ));
    }

    @PostMapping("/admin/deliveries/{id}/assign")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and hasAuthority('PERM_ASSIGN_DELIVERIES')")
    @Operation(summary = "Assign or reassign an approved delivery partner")
    public ResponseEntity<ApiResponse<DeliveryPhase8Dtos.DeliveryDto>> assignPartner(
            @PathVariable Long id,
            @Valid @RequestBody DeliveryPhase8Dtos.AssignDeliveryRequest req,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Delivery partner assigned successfully",
                deliveryAssignmentService.assignPartner(id, req, SecurityUtils.getCurrentUserId(), httpRequest)
        ));
    }

    @PostMapping("/admin/deliveries/{id}/reschedule")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and hasAuthority('PERM_ASSIGN_DELIVERIES')")
    @Operation(summary = "Reschedule an active delivery date/slot")
    public ResponseEntity<ApiResponse<DeliveryPhase8Dtos.DeliveryDto>> rescheduleDelivery(
            @PathVariable Long id,
            @Valid @RequestBody DeliveryPhase8Dtos.RescheduleDeliveryRequest req,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Delivery rescheduled successfully",
                deliveryAssignmentService.rescheduleDelivery(id, req, SecurityUtils.getCurrentUserId(), httpRequest)
        ));
    }

    @PostMapping("/admin/deliveries/{id}/admin-override-complete")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and hasAuthority('PERM_MANAGE_ORDERS')")
    @Operation(summary = "Audited admin override to complete delivery without customer OTP")
    public ResponseEntity<ApiResponse<DeliveryPhase8Dtos.DeliveryDto>> adminOverrideComplete(
            @PathVariable Long id,
            @Valid @RequestBody DeliveryPhase8Dtos.AdminDeliveryOverrideRequest req,
            HttpServletRequest httpRequest
    ) {
        deliveryOtpService.adminOverrideCompleteDelivery(
                id, SecurityUtils.getCurrentUserId(), req.getReason(), req.getRecipientName(), httpRequest
        );
        return ResponseEntity.ok(ApiResponse.ok(
                "Delivery completed via audited admin override",
                deliveryAssignmentService.getDeliveryDetails(id, SecurityUtils.getCurrentUserId(), true)
        ));
    }

    @GetMapping("/admin/deliveries/reports")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and hasAuthority('PERM_VIEW_DELIVERY_REPORTS')")
    @Operation(summary = "Delivery logistics SLA, unassigned queue, and COD metrics report")
    public ResponseEntity<ApiResponse<DeliveryPhase8Dtos.DeliveryDashboardReportDto>> deliveryReports() {
        return ResponseEntity.ok(ApiResponse.ok(deliveryAssignmentService.getDeliveryDashboardReport()));
    }

    @GetMapping("/admin/delivery-partners")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and hasAuthority('PERM_MANAGE_DELIVERY_PARTNERS')")
    @Operation(summary = "List delivery partners with active workload and unsettled COD balance")
    public ResponseEntity<ApiResponse<PagedResponse<DeliveryPhase8Dtos.DeliveryPartnerSummaryDto>>> listPartners(
            @RequestParam(required = false) VerificationStatus verificationStatus,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(deliveryAssignmentService.listPartners(verificationStatus, page, size)));
    }

    @GetMapping("/admin/delivery-partners/available")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and hasAuthority('PERM_ASSIGN_DELIVERIES')")
    @Operation(summary = "List approved active delivery partners available for assignment")
    public ResponseEntity<ApiResponse<List<DeliveryPhase8Dtos.DeliveryPartnerSummaryDto>>> listAvailablePartners() {
        return ResponseEntity.ok(ApiResponse.ok(deliveryAssignmentService.listAvailableApprovedPartners()));
    }

    @PatchMapping("/admin/delivery-partners/{profileId}")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and hasAuthority('PERM_MANAGE_DELIVERY_PARTNERS')")
    @Operation(summary = "Update delivery partner capacity, service area, or operational active flag")
    public ResponseEntity<ApiResponse<DeliveryPhase8Dtos.DeliveryPartnerSummaryDto>> adminUpdatePartner(
            @PathVariable Long profileId,
            @Valid @RequestBody DeliveryPhase8Dtos.UpdatePartnerOperationalRequest req
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Delivery partner profile updated",
                deliveryAssignmentService.updatePartnerProfile(profileId, SecurityUtils.getCurrentUserId(), true, req)
        ));
    }
}
