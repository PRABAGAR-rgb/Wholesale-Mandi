package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.erp.FinanceDtos;
import com.freshbulk.enums.PaymentPartyType;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.BusinessPaymentService;
import com.freshbulk.service.CreditManagementService;
import com.freshbulk.service.CustomerLedgerService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/customer")
@RequiredArgsConstructor
@PreAuthorize("hasRole('CUSTOMER')")
@Tag(name = "Customer Credit & Ledger", description = "Authenticated customer's own credit facility, ledger, and payment history")
public class CustomerErpFinanceController {

    private final CreditManagementService creditManagementService;
    private final CustomerLedgerService customerLedgerService;
    private final BusinessPaymentService paymentService;

    @GetMapping("/credit")
    public ResponseEntity<ApiResponse<FinanceDtos.CreditAccountDto>> getOwnCredit() {
        return ResponseEntity.ok(ApiResponse.ok(
                "Customer credit account retrieved",
                creditManagementService.getCustomerCreditSummary(SecurityUtils.getCurrentUserId())
        ));
    }

    @GetMapping("/ledger")
    @PreAuthorize("hasAuthority('PERM_VIEW_CUSTOMER_LEDGER')")
    public ResponseEntity<ApiResponse<FinanceDtos.CustomerLedgerSummaryDto>> getOwnLedger() {
        Long customerId = SecurityUtils.getCurrentUserId();
        var creditDto = creditManagementService.getCustomerCreditSummary(customerId);
        return ResponseEntity.ok(ApiResponse.ok(
                "Customer account ledger retrieved",
                customerLedgerService.getCustomerLedgerSummary(customerId, creditDto)
        ));
    }

    @GetMapping("/payments")
    public ResponseEntity<ApiResponse<PagedResponse<FinanceDtos.BusinessPaymentDto>>> getOwnPayments(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Customer payment history retrieved",
                paymentService.searchPayments(
                        PaymentPartyType.CUSTOMER,
                        SecurityUtils.getCurrentUserId(),
                        null, null, null, null, null, page, size
                )
        ));
    }
}
