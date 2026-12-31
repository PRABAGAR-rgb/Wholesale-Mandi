package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.phase8.PaymentPhase8Dtos;
import com.freshbulk.enums.RefundStatus;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.RefundService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Refunds", description = "Full and partial refunds integrated with Razorpay and credit notes")
public class RefundController {

    private final RefundService refundService;

    @PostMapping("/refunds")
    @PreAuthorize("(hasRole('CUSTOMER') and hasAuthority('PERM_MANAGE_RETURNS')) or (hasAnyRole('ADMIN','SUPER_ADMIN') and hasAuthority('PERM_PROCESS_REFUNDS'))")
    @Operation(summary = "Submit a refund request for a paid order")
    public ResponseEntity<ApiResponse<PaymentPhase8Dtos.RefundDto>> requestRefund(
            @Valid @RequestBody PaymentPhase8Dtos.RequestRefundRequest req,
            HttpServletRequest httpRequest
    ) {
        boolean isAdmin = SecurityUtils.hasAnyRole("ADMIN", "SUPER_ADMIN");
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(
                        "Refund request submitted",
                        refundService.requestRefund(req, SecurityUtils.getCurrentUserId(), isAdmin, httpRequest)
                ));
    }

    @GetMapping("/refunds/my")
    @PreAuthorize("hasRole('CUSTOMER') and hasAuthority('PERM_MANAGE_RETURNS')")
    @Operation(summary = "List authenticated customer refund requests")
    public ResponseEntity<ApiResponse<PagedResponse<PaymentPhase8Dtos.RefundDto>>> myRefunds(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                refundService.getCustomerRefunds(SecurityUtils.getCurrentUserId(), page, size)
        ));
    }

    @GetMapping("/admin/refunds")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and hasAuthority('PERM_PROCESS_REFUNDS')")
    @Operation(summary = "List all customer refund requests")
    public ResponseEntity<ApiResponse<PagedResponse<PaymentPhase8Dtos.RefundDto>>> adminRefunds(
            @RequestParam(required = false) RefundStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(refundService.getAdminRefunds(status, page, size)));
    }

    @PostMapping("/admin/refunds/{id}/approve")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and hasAuthority('PERM_PROCESS_REFUNDS')")
    @Operation(summary = "Approve a requested refund")
    public ResponseEntity<ApiResponse<PaymentPhase8Dtos.RefundDto>> approveRefund(
            @PathVariable Long id,
            @RequestBody(required = false) PaymentPhase8Dtos.RefundDecisionRequest req,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Refund approved",
                refundService.approveRefund(id, req, SecurityUtils.getCurrentUserId(), httpRequest)
        ));
    }

    @PostMapping("/admin/refunds/{id}/reject")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and hasAuthority('PERM_PROCESS_REFUNDS')")
    @Operation(summary = "Reject a refund request")
    public ResponseEntity<ApiResponse<PaymentPhase8Dtos.RefundDto>> rejectRefund(
            @PathVariable Long id,
            @RequestBody(required = false) PaymentPhase8Dtos.RefundDecisionRequest req,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Refund rejected",
                refundService.rejectRefund(id, req, SecurityUtils.getCurrentUserId(), httpRequest)
        ));
    }

    @PostMapping("/admin/refunds/{id}/process")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and hasAuthority('PERM_PROCESS_REFUNDS')")
    @Operation(summary = "Process an approved refund via Razorpay or manual settlement and issue credit note")
    public ResponseEntity<ApiResponse<PaymentPhase8Dtos.RefundDto>> processRefund(
            @PathVariable Long id,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Refund processing executed",
                refundService.processRefund(id, SecurityUtils.getCurrentUserId(), httpRequest)
        ));
    }
}
