package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.erp.BusinessReportDtos;
import com.freshbulk.dto.erp.FinanceDtos;
import com.freshbulk.enums.PaymentPartyType;
import com.freshbulk.enums.PaymentVerificationStatus;
import com.freshbulk.exception.ForbiddenActionException;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.BusinessPaymentService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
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

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/admin/payments")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
@Tag(name = "Manual Payments", description = "Customer and supplier manual payment recording, verification, allocation, and aging")
public class BusinessPaymentController {

    private final BusinessPaymentService paymentService;

    @PostMapping
    @PreAuthorize("hasAnyAuthority('PERM_RECORD_CUSTOMER_PAYMENT', 'PERM_RECORD_SUPPLIER_PAYMENT')")
    public ResponseEntity<ApiResponse<FinanceDtos.BusinessPaymentDto>> recordPayment(
            @Valid @RequestBody FinanceDtos.RecordPaymentRequest request,
            HttpServletRequest httpRequest
    ) {
        if (request.getPartyType() == PaymentPartyType.CUSTOMER && !SecurityUtils.hasAuthority("PERM_RECORD_CUSTOMER_PAYMENT")) {
            throw new ForbiddenActionException("Missing permission PERM_RECORD_CUSTOMER_PAYMENT");
        }
        if (request.getPartyType() == PaymentPartyType.SUPPLIER && !SecurityUtils.hasAuthority("PERM_RECORD_SUPPLIER_PAYMENT")) {
            throw new ForbiddenActionException("Missing permission PERM_RECORD_SUPPLIER_PAYMENT");
        }
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(
                        "Manual payment recorded",
                        paymentService.recordPayment(request, SecurityUtils.getCurrentUserId(), httpRequest)
                ));
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('PERM_RECORD_CUSTOMER_PAYMENT', 'PERM_RECORD_SUPPLIER_PAYMENT', 'PERM_VIEW_CUSTOMER_LEDGER', 'PERM_VIEW_SUPPLIER_LEDGER')")
    public ResponseEntity<ApiResponse<PagedResponse<FinanceDtos.BusinessPaymentDto>>> listPayments(
            @RequestParam(required = false) PaymentPartyType partyType,
            @RequestParam(required = false) Long customerId,
            @RequestParam(required = false) Long supplierId,
            @RequestParam(required = false) PaymentVerificationStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Business payments retrieved",
                paymentService.searchPayments(partyType, customerId, supplierId, status, fromDate, toDate, search, page, size)
        ));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('PERM_RECORD_CUSTOMER_PAYMENT', 'PERM_RECORD_SUPPLIER_PAYMENT', 'PERM_VIEW_CUSTOMER_LEDGER', 'PERM_VIEW_SUPPLIER_LEDGER')")
    public ResponseEntity<ApiResponse<FinanceDtos.BusinessPaymentDto>> getPayment(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("Payment retrieved", paymentService.getPayment(id)));
    }

    @PostMapping("/{id}/confirm")
    @PreAuthorize("hasAnyAuthority('PERM_RECORD_CUSTOMER_PAYMENT', 'PERM_RECORD_SUPPLIER_PAYMENT')")
    public ResponseEntity<ApiResponse<FinanceDtos.BusinessPaymentDto>> confirmPayment(
            @PathVariable Long id,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Payment confirmed and posted to ledger",
                paymentService.confirmPayment(id, SecurityUtils.getCurrentUserId(), httpRequest)
        ));
    }

    @PostMapping("/{id}/reverse")
    @PreAuthorize("hasAnyAuthority('PERM_RECORD_CUSTOMER_PAYMENT', 'PERM_RECORD_SUPPLIER_PAYMENT')")
    public ResponseEntity<ApiResponse<FinanceDtos.BusinessPaymentDto>> reversePayment(
            @PathVariable Long id,
            @Valid @RequestBody FinanceDtos.ReverseReasonRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Payment reversed cleanly",
                paymentService.reversePayment(id, request.getReason(), SecurityUtils.getCurrentUserId(), httpRequest)
        ));
    }

    @GetMapping("/aging")
    @PreAuthorize("hasAnyAuthority('PERM_VIEW_FINANCIAL_REPORTS', 'PERM_VIEW_CUSTOMER_LEDGER', 'PERM_VIEW_SUPPLIER_LEDGER')")
    public ResponseEntity<ApiResponse<BusinessReportDtos.PaymentAgingReportDto>> getAgingReport(
            @RequestParam(required = false) PaymentPartyType partyType
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Payment aging report generated", paymentService.generateAgingReport(partyType)));
    }
}
