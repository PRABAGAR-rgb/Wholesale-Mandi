package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.erp.FinanceDtos;
import com.freshbulk.enums.CreditStatus;
import com.freshbulk.enums.CustomerLedgerEntryType;
import com.freshbulk.enums.SupplierLedgerEntryType;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.CreditManagementService;
import com.freshbulk.service.CustomerLedgerService;
import com.freshbulk.service.SupplierLedgerService;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
@Tag(name = "Credit & Ledgers", description = "Customer credit approvals, customer receivable ledger, and supplier payable ledger")
public class CustomerCreditAndLedgerController {

    private final CreditManagementService creditManagementService;
    private final CustomerLedgerService customerLedgerService;
    private final SupplierLedgerService supplierLedgerService;

    // ==================== CREDIT MANAGEMENT ====================

    @GetMapping("/credit")
    @PreAuthorize("hasAnyAuthority('PERM_APPROVE_CUSTOMER_CREDIT', 'PERM_MANAGE_CUSTOMERS', 'PERM_VIEW_CUSTOMER_LEDGER')")
    public ResponseEntity<ApiResponse<PagedResponse<FinanceDtos.CreditAccountDto>>> listCreditAccounts(
            @RequestParam(required = false) CreditStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        var p = creditManagementService.searchCreditAccounts(status, search, page, size);
        return ResponseEntity.ok(ApiResponse.ok("Credit accounts retrieved", PagedResponse.fromPage(p)));
    }

    @GetMapping("/credit/customers/{customerId}")
    @PreAuthorize("hasAnyAuthority('PERM_APPROVE_CUSTOMER_CREDIT', 'PERM_MANAGE_CUSTOMERS', 'PERM_VIEW_CUSTOMER_LEDGER')")
    public ResponseEntity<ApiResponse<FinanceDtos.CreditAccountDto>> getCustomerCredit(@PathVariable Long customerId) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Customer credit retrieved",
                creditManagementService.getCustomerCreditSummary(customerId)
        ));
    }

    @PutMapping("/credit/customers/{customerId}")
    @PreAuthorize("hasAuthority('PERM_APPROVE_CUSTOMER_CREDIT')")
    public ResponseEntity<ApiResponse<FinanceDtos.CreditAccountDto>> configureCustomerCredit(
            @PathVariable Long customerId,
            @Valid @RequestBody FinanceDtos.CreditApproveRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Customer credit configuration saved",
                creditManagementService.configureCreditAccount(customerId, request, SecurityUtils.getCurrentUserId(), httpRequest)
        ));
    }

    // ==================== CUSTOMER LEDGER ====================

    @GetMapping("/ledgers/customers")
    @PreAuthorize("hasAuthority('PERM_VIEW_CUSTOMER_LEDGER')")
    public ResponseEntity<ApiResponse<PagedResponse<FinanceDtos.CustomerLedgerEntryDto>>> searchCustomerLedger(
            @RequestParam(required = false) Long customerId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) CustomerLedgerEntryType entryType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        var p = customerLedgerService.searchEntries(customerId, fromDate, toDate, entryType, page, size);
        return ResponseEntity.ok(ApiResponse.ok("Customer ledger entries retrieved", PagedResponse.fromPage(p)));
    }

    @GetMapping("/ledgers/customers/{customerId}")
    @PreAuthorize("hasAuthority('PERM_VIEW_CUSTOMER_LEDGER')")
    public ResponseEntity<ApiResponse<FinanceDtos.CustomerLedgerSummaryDto>> getCustomerLedger(@PathVariable Long customerId) {
        var creditDto = creditManagementService.getCustomerCreditSummary(customerId);
        return ResponseEntity.ok(ApiResponse.ok(
                "Customer ledger retrieved",
                customerLedgerService.getCustomerLedgerSummary(customerId, creditDto)
        ));
    }

    @PostMapping("/ledgers/customers/{customerId}/adjustments")
    @PreAuthorize("hasAuthority('PERM_RECORD_CUSTOMER_PAYMENT')")
    public ResponseEntity<ApiResponse<FinanceDtos.CustomerLedgerEntryDto>> postCustomerAdjustment(
            @PathVariable Long customerId,
            @Valid @RequestBody FinanceDtos.CustomerLedgerAdjustmentRequest request,
            HttpServletRequest httpRequest
    ) {
        var entry = customerLedgerService.recordAdjustment(customerId, request, SecurityUtils.getCurrentUserId(), httpRequest);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Customer ledger adjustment posted", customerLedgerService.toDto(entry)));
    }

    @PostMapping("/ledgers/customers/entries/{entryId}/reverse")
    @PreAuthorize("hasAuthority('PERM_RECORD_CUSTOMER_PAYMENT')")
    public ResponseEntity<ApiResponse<FinanceDtos.CustomerLedgerEntryDto>> reverseCustomerEntry(
            @PathVariable Long entryId,
            @Valid @RequestBody FinanceDtos.ReverseReasonRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Customer ledger entry reversed",
                customerLedgerService.reverseEntry(entryId, request.getReason(), SecurityUtils.getCurrentUserId(), httpRequest)
        ));
    }

    // ==================== SUPPLIER LEDGER ====================

    @GetMapping("/ledgers/suppliers")
    @PreAuthorize("hasAuthority('PERM_VIEW_SUPPLIER_LEDGER')")
    public ResponseEntity<ApiResponse<PagedResponse<FinanceDtos.SupplierLedgerEntryDto>>> searchSupplierLedger(
            @RequestParam(required = false) Long supplierId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) SupplierLedgerEntryType entryType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        var p = supplierLedgerService.searchEntries(supplierId, fromDate, toDate, entryType, page, size);
        return ResponseEntity.ok(ApiResponse.ok("Supplier ledger entries retrieved", PagedResponse.fromPage(p)));
    }

    @GetMapping("/ledgers/suppliers/{supplierId}")
    @PreAuthorize("hasAuthority('PERM_VIEW_SUPPLIER_LEDGER')")
    public ResponseEntity<ApiResponse<FinanceDtos.SupplierLedgerSummaryDto>> getSupplierLedger(@PathVariable Long supplierId) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Supplier ledger retrieved",
                supplierLedgerService.getSupplierLedgerSummary(supplierId)
        ));
    }

    @PostMapping("/ledgers/suppliers/{supplierId}/adjustments")
    @PreAuthorize("hasAuthority('PERM_RECORD_SUPPLIER_PAYMENT')")
    public ResponseEntity<ApiResponse<FinanceDtos.SupplierLedgerEntryDto>> postSupplierAdjustment(
            @PathVariable Long supplierId,
            @Valid @RequestBody FinanceDtos.SupplierLedgerAdjustmentRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(
                        "Supplier ledger adjustment posted",
                        supplierLedgerService.recordAdjustment(supplierId, request, SecurityUtils.getCurrentUserId(), httpRequest)
                ));
    }

    @PostMapping("/ledgers/suppliers/entries/{entryId}/reverse")
    @PreAuthorize("hasAuthority('PERM_RECORD_SUPPLIER_PAYMENT')")
    public ResponseEntity<ApiResponse<FinanceDtos.SupplierLedgerEntryDto>> reverseSupplierEntry(
            @PathVariable Long entryId,
            @Valid @RequestBody FinanceDtos.ReverseReasonRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Supplier ledger entry reversed",
                supplierLedgerService.reverseEntry(entryId, request.getReason(), SecurityUtils.getCurrentUserId(), httpRequest)
        ));
    }
}
