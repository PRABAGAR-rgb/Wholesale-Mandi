package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.phase8.PaymentPhase8Dtos;
import com.freshbulk.enums.PaymentMethod;
import com.freshbulk.enums.PaymentStatus;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.PaymentReconciliationService;
import com.freshbulk.service.RazorpayPaymentService;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Online Payments & Reconciliation", description = "Razorpay online payment lifecycle and reconciliation")
public class PaymentController {

    private final RazorpayPaymentService razorpayPaymentService;
    private final PaymentReconciliationService reconciliationService;

    @PostMapping("/payments/razorpay/create-order")
    @PreAuthorize("hasRole('CUSTOMER') and hasAuthority('PERM_PLACE_ORDERS')")
    @Operation(summary = "Create or initialize a Razorpay checkout order for an unpaid wholesale order")
    public ResponseEntity<ApiResponse<PaymentPhase8Dtos.RazorpayCheckoutOrderResponse>> createOrder(
            @Valid @RequestBody PaymentPhase8Dtos.CreateRazorpayOrderRequest req,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Razorpay checkout session ready",
                razorpayPaymentService.createOrRetryOrder(req.getOrderId(), SecurityUtils.getCurrentUserId(), httpRequest)
        ));
    }

    @PostMapping("/payments/razorpay/verify")
    @PreAuthorize("hasRole('CUSTOMER') and hasAuthority('PERM_PLACE_ORDERS')")
    @Operation(summary = "Verify Razorpay payment signature and confirm order payment on backend")
    public ResponseEntity<ApiResponse<PaymentPhase8Dtos.GatewayPaymentDto>> verifyPayment(
            @Valid @RequestBody PaymentPhase8Dtos.VerifyRazorpayPaymentRequest req,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Payment verified successfully",
                razorpayPaymentService.verifyPayment(req, SecurityUtils.getCurrentUserId(), httpRequest)
        ));
    }

    @PostMapping("/payments/{paymentId}/retry")
    @PreAuthorize("hasRole('CUSTOMER') and hasAuthority('PERM_PLACE_ORDERS')")
    @Operation(summary = "Retry an unpaid or expired online payment attempt")
    public ResponseEntity<ApiResponse<PaymentPhase8Dtos.RazorpayCheckoutOrderResponse>> retryPayment(
            @PathVariable Long paymentId,
            HttpServletRequest httpRequest
    ) {
        PaymentPhase8Dtos.GatewayPaymentDto existing = razorpayPaymentService.getPaymentStatus(
                paymentId, SecurityUtils.getCurrentUserId(), false
        );
        return ResponseEntity.ok(ApiResponse.ok(
                "Fresh Razorpay checkout session ready",
                razorpayPaymentService.createOrRetryOrder(existing.getOrderId(), SecurityUtils.getCurrentUserId(), httpRequest)
        ));
    }

    @GetMapping("/payments/{id}/status")
    @PreAuthorize("(hasRole('CUSTOMER') and hasAuthority('PERM_VIEW_OWN_ORDERS')) or hasAnyRole('ADMIN','SUPER_ADMIN')")
    @Operation(summary = "Check gateway payment status and attempts")
    public ResponseEntity<ApiResponse<PaymentPhase8Dtos.GatewayPaymentDto>> getPaymentStatus(@PathVariable Long id) {
        boolean isAdmin = SecurityUtils.hasAnyRole("ADMIN", "SUPER_ADMIN");
        return ResponseEntity.ok(ApiResponse.ok(
                razorpayPaymentService.getPaymentStatus(id, SecurityUtils.getCurrentUserId(), isAdmin)
        ));
    }

    @GetMapping("/payments/my")
    @PreAuthorize("hasRole('CUSTOMER') and hasAuthority('PERM_VIEW_OWN_ORDERS')")
    @Operation(summary = "List authenticated customer online and offline payment records")
    public ResponseEntity<ApiResponse<PagedResponse<PaymentPhase8Dtos.GatewayPaymentDto>>> myPayments(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                razorpayPaymentService.getCustomerPayments(SecurityUtils.getCurrentUserId(), page, size)
        ));
    }

    @GetMapping("/orders/{orderId}/payments")
    @PreAuthorize("(hasRole('CUSTOMER') and hasAuthority('PERM_VIEW_OWN_ORDERS')) or hasAnyRole('ADMIN','SUPER_ADMIN')")
    @Operation(summary = "List all payment records and attempts for a specific order")
    public ResponseEntity<ApiResponse<List<PaymentPhase8Dtos.GatewayPaymentDto>>> getOrderPayments(@PathVariable Long orderId) {
        boolean isAdmin = SecurityUtils.hasAnyRole("ADMIN", "SUPER_ADMIN");
        return ResponseEntity.ok(ApiResponse.ok(
                razorpayPaymentService.getOrderPayments(orderId, SecurityUtils.getCurrentUserId(), isAdmin)
        ));
    }

    @GetMapping("/admin/payments/gateway")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and hasAuthority('PERM_VIEW_PAYMENTS')")
    @Operation(summary = "Search all platform gateway and manual payments")
    public ResponseEntity<ApiResponse<PagedResponse<PaymentPhase8Dtos.GatewayPaymentDto>>> adminGatewayPayments(
            @RequestParam(required = false) PaymentStatus status,
            @RequestParam(required = false) PaymentMethod method,
            @RequestParam(required = false) String provider,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                razorpayPaymentService.searchAdminPayments(status, method, provider, search, page, size)
        ));
    }

    @GetMapping("/admin/payments/gateway/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and hasAuthority('PERM_VIEW_PAYMENTS')")
    @Operation(summary = "Inspect gateway payment details and attempt history")
    public ResponseEntity<ApiResponse<PaymentPhase8Dtos.GatewayPaymentDto>> adminPaymentDetails(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(
                razorpayPaymentService.getPaymentStatus(id, SecurityUtils.getCurrentUserId(), true)
        ));
    }

    @PostMapping("/admin/payments/{id}/reconcile")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and hasAuthority('PERM_RECONCILE_PAYMENTS')")
    @Operation(summary = "Reconcile a payment record directly against Razorpay")
    public ResponseEntity<ApiResponse<PaymentPhase8Dtos.ReconciliationRecordDto>> reconcilePayment(
            @PathVariable Long id,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Payment reconciliation completed",
                reconciliationService.reconcilePayment(id, SecurityUtils.getCurrentUserId(), httpRequest)
        ));
    }

    @GetMapping("/admin/payments/reconciliation")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and hasAuthority('PERM_RECONCILE_PAYMENTS')")
    @Operation(summary = "List payment reconciliation logs")
    public ResponseEntity<ApiResponse<PagedResponse<PaymentPhase8Dtos.ReconciliationRecordDto>>> reconciliationLogs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(reconciliationService.listLogs(page, size)));
    }

    @GetMapping("/admin/payments/summary")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and hasAuthority('PERM_VIEW_PAYMENTS')")
    @Operation(summary = "Get unified payment, refund, invoice, and reconciliation dashboard KPIs")
    public ResponseEntity<ApiResponse<PaymentPhase8Dtos.PaymentDashboardSummaryDto>> paymentSummary() {
        return ResponseEntity.ok(ApiResponse.ok(reconciliationService.getDashboardSummary()));
    }
}
