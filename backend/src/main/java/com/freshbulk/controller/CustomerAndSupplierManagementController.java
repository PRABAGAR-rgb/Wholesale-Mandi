package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.erp.FinanceDtos;
import com.freshbulk.dto.erp.PurchaseDtos;
import com.freshbulk.dto.erp.ReturnAndOrderExtDtos;
import com.freshbulk.enums.BusinessType;
import com.freshbulk.enums.CustomerSegment;
import com.freshbulk.enums.VerificationStatus;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.CustomerSupplierCrmService;
import com.freshbulk.service.SupplierPerformanceService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/crm")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
@Tag(name = "CRM Management", description = "Customer and supplier directories, segmentation, notes, and performance")
public class CustomerAndSupplierManagementController {

    private final CustomerSupplierCrmService crmService;
    private final SupplierPerformanceService supplierPerformanceService;

    @GetMapping("/customers")
    @PreAuthorize("hasAuthority('PERM_MANAGE_CUSTOMERS')")
    public ResponseEntity<ApiResponse<PagedResponse<ReturnAndOrderExtDtos.CustomerCrmSummaryDto>>> listCustomers(
            @RequestParam(required = false) BusinessType businessType,
            @RequestParam(required = false) CustomerSegment segment,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Customers retrieved",
                crmService.searchCustomers(businessType, segment, search, page, size)
        ));
    }

    @GetMapping("/customers/{customerId}")
    @PreAuthorize("hasAuthority('PERM_MANAGE_CUSTOMERS')")
    public ResponseEntity<ApiResponse<ReturnAndOrderExtDtos.CustomerCrmSummaryDto>> getCustomer(@PathVariable Long customerId) {
        return ResponseEntity.ok(ApiResponse.ok("Customer retrieved", crmService.getCustomerDetails(customerId)));
    }

    @PatchMapping("/customers/{customerId}/segment")
    @PreAuthorize("hasAuthority('PERM_MANAGE_CUSTOMERS')")
    public ResponseEntity<ApiResponse<ReturnAndOrderExtDtos.CustomerCrmSummaryDto>> updateCustomerSegment(
            @PathVariable Long customerId,
            @Valid @RequestBody FinanceDtos.CustomerSegmentUpdateRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Customer segment updated",
                crmService.updateCustomerSegment(customerId, request, SecurityUtils.getCurrentUserId(), httpRequest)
        ));
    }

    @GetMapping("/suppliers")
    @PreAuthorize("hasAuthority('PERM_MANAGE_SUPPLIERS')")
    public ResponseEntity<ApiResponse<PagedResponse<ReturnAndOrderExtDtos.SupplierCrmSummaryDto>>> listSuppliers(
            @RequestParam(required = false) VerificationStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Suppliers retrieved",
                crmService.searchSuppliers(status, search, page, size)
        ));
    }

    @GetMapping("/suppliers/{supplierId}")
    @PreAuthorize("hasAuthority('PERM_MANAGE_SUPPLIERS')")
    public ResponseEntity<ApiResponse<ReturnAndOrderExtDtos.SupplierCrmSummaryDto>> getSupplier(@PathVariable Long supplierId) {
        return ResponseEntity.ok(ApiResponse.ok("Supplier retrieved", crmService.getSupplierDetails(supplierId)));
    }

    @PatchMapping("/suppliers/{supplierId}")
    @PreAuthorize("hasAuthority('PERM_MANAGE_SUPPLIERS')")
    public ResponseEntity<ApiResponse<ReturnAndOrderExtDtos.SupplierCrmSummaryDto>> updateSupplierNotes(
            @PathVariable Long supplierId,
            @Valid @RequestBody ReturnAndOrderExtDtos.UpdateSupplierCrmRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Supplier CRM notes updated",
                crmService.updateSupplierCrmNotes(supplierId, request, SecurityUtils.getCurrentUserId(), httpRequest)
        ));
    }

    @GetMapping("/suppliers/{supplierId}/performance")
    @PreAuthorize("hasAuthority('PERM_MANAGE_SUPPLIERS')")
    public ResponseEntity<ApiResponse<PurchaseDtos.SupplierPerformanceDto>> getSupplierPerformance(@PathVariable Long supplierId) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Supplier performance calculated",
                supplierPerformanceService.calculateSupplierPerformance(supplierId)
        ));
    }
}
