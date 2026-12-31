package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.phase8.DeliveryPhase8Dtos;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.DeliveryOtpService;
import com.freshbulk.service.DeliveryTrackingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
@Tag(name = "Order Tracking & Delivery OTP", description = "Customer live order tracking and customer-only delivery OTP generation")
public class DeliveryTrackingController {

    private final DeliveryTrackingService trackingService;
    private final DeliveryOtpService deliveryOtpService;

    @GetMapping("/{orderId}/tracking")
    @PreAuthorize("(hasRole('CUSTOMER') and hasAuthority('PERM_TRACK_OWN_ORDER')) or hasAnyRole('ADMIN','SUPER_ADMIN')")
    @Operation(summary = "View real-time order delivery tracking, partner vehicle, coordinates, and timeline")
    public ResponseEntity<ApiResponse<DeliveryPhase8Dtos.OrderTrackingDto>> trackByOrderId(@PathVariable Long orderId) {
        boolean isAdmin = SecurityUtils.hasAnyRole("ADMIN", "SUPER_ADMIN");
        return ResponseEntity.ok(ApiResponse.ok(
                trackingService.getOrderTracking(orderId, SecurityUtils.getCurrentUserId(), isAdmin)
        ));
    }

    @GetMapping("/track/{orderNumber}")
    @PreAuthorize("(hasRole('CUSTOMER') and hasAuthority('PERM_TRACK_OWN_ORDER')) or hasAnyRole('ADMIN','SUPER_ADMIN')")
    @Operation(summary = "View order tracking by order number")
    public ResponseEntity<ApiResponse<DeliveryPhase8Dtos.OrderTrackingDto>> trackByOrderNumber(@PathVariable String orderNumber) {
        boolean isAdmin = SecurityUtils.hasAnyRole("ADMIN", "SUPER_ADMIN");
        return ResponseEntity.ok(ApiResponse.ok(
                trackingService.getOrderTrackingByNumber(orderNumber, SecurityUtils.getCurrentUserId(), isAdmin)
        ));
    }

    @PostMapping("/{orderId}/delivery-otp/generate")
    @PreAuthorize("hasRole('CUSTOMER') and hasAuthority('PERM_TRACK_OWN_ORDER')")
    @Operation(summary = "Generate or resend 6-digit delivery OTP exclusively to the owning customer")
    public ResponseEntity<ApiResponse<Map<String, Object>>> requestCustomerDeliveryOtp(@PathVariable Long orderId) {
        var result = deliveryOtpService.requestCustomerDeliveryOtp(orderId, SecurityUtils.getCurrentUserId());
        return ResponseEntity.ok(ApiResponse.ok(
                "Delivery confirmation OTP issued and emailed",
                Map.of(
                        "otp", result.customerDeliveryOtp(),
                        "expiresAt", result.expiresAt()
                )
        ));
    }
}
