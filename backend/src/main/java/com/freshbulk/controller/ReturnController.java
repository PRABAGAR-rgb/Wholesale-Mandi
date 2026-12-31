package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.erp.FinanceDtos;
import com.freshbulk.dto.erp.ReturnAndOrderExtDtos;
import com.freshbulk.enums.CustomerReturnStatus;
import com.freshbulk.enums.PurchaseReturnStatus;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.ReturnService;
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
@Tag(name = "Returns Management", description = "Customer perishable returns and supplier purchase return workflows")
public class ReturnController {

    private final ReturnService returnService;

    // ==================== CUSTOMER RETURNS ====================

    @PostMapping("/returns")
    @PreAuthorize("hasRole('CUSTOMER') and hasAuthority('PERM_MANAGE_RETURNS')")
    public ResponseEntity<ApiResponse<ReturnAndOrderExtDtos.CustomerReturnDto>> createCustomerReturn(
            @Valid @RequestBody ReturnAndOrderExtDtos.CreateCustomerReturnRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(
                        "Return request submitted",
                        returnService.createCustomerReturn(SecurityUtils.getCurrentUserId(), request, httpRequest)
                ));
    }

    @GetMapping("/returns/my")
    @PreAuthorize("hasRole('CUSTOMER') and hasAuthority('PERM_MANAGE_RETURNS')")
    public ResponseEntity<ApiResponse<PagedResponse<ReturnAndOrderExtDtos.CustomerReturnDto>>> myReturns(
            @RequestParam(required = false) CustomerReturnStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "My return requests retrieved",
                returnService.searchCustomerReturns(SecurityUtils.getCurrentUserId(), status, search, page, size)
        ));
    }

    @GetMapping("/returns/{id}")
    @PreAuthorize("hasRole('CUSTOMER') and hasAuthority('PERM_MANAGE_RETURNS')")
    public ResponseEntity<ApiResponse<ReturnAndOrderExtDtos.CustomerReturnDto>> getCustomerReturn(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Return retrieved",
                returnService.getCustomerReturn(id, SecurityUtils.getCurrentUserId())
        ));
    }

    // ==================== ADMIN CUSTOMER RETURNS ====================

    @GetMapping("/admin/returns/customers")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAnyAuthority('PERM_MANAGE_RETURNS', 'PERM_APPROVE_RETURNS')")
    public ResponseEntity<ApiResponse<PagedResponse<ReturnAndOrderExtDtos.CustomerReturnDto>>> adminListCustomerReturns(
            @RequestParam(required = false) Long customerId,
            @RequestParam(required = false) CustomerReturnStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Customer returns retrieved",
                returnService.searchCustomerReturns(customerId, status, search, page, size)
        ));
    }

    @PostMapping("/admin/returns/customers/{id}/approve")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_APPROVE_RETURNS')")
    public ResponseEntity<ApiResponse<ReturnAndOrderExtDtos.CustomerReturnDto>> approveCustomerReturn(
            @PathVariable Long id,
            @RequestParam(required = false) String notes,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Customer return approved",
                returnService.approveCustomerReturn(id, notes, SecurityUtils.getCurrentUserId(), httpRequest)
        ));
    }

    @PostMapping("/admin/returns/customers/{id}/reject")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_APPROVE_RETURNS')")
    public ResponseEntity<ApiResponse<ReturnAndOrderExtDtos.CustomerReturnDto>> rejectCustomerReturn(
            @PathVariable Long id,
            @Valid @RequestBody FinanceDtos.ReverseReasonRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Customer return rejected",
                returnService.rejectCustomerReturn(id, request.getReason(), SecurityUtils.getCurrentUserId(), httpRequest)
        ));
    }

    @PostMapping("/admin/returns/customers/{id}/inspect")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_APPROVE_RETURNS')")
    public ResponseEntity<ApiResponse<ReturnAndOrderExtDtos.CustomerReturnDto>> inspectCustomerReturn(
            @PathVariable Long id,
            @Valid @RequestBody ReturnAndOrderExtDtos.InspectCustomerReturnRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Return inspection completed and ledger credit posted",
                returnService.inspectAndCompleteCustomerReturn(id, request, SecurityUtils.getCurrentUserId(), httpRequest)
        ));
    }

    // ==================== ADMIN PURCHASE RETURNS ====================

    @PostMapping("/admin/returns/purchases")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_MANAGE_RETURNS')")
    public ResponseEntity<ApiResponse<ReturnAndOrderExtDtos.PurchaseReturnDto>> createPurchaseReturn(
            @Valid @RequestBody ReturnAndOrderExtDtos.CreatePurchaseReturnRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(
                        "Purchase return recorded",
                        returnService.createPurchaseReturn(request, SecurityUtils.getCurrentUserId(), httpRequest)
                ));
    }

    @GetMapping("/admin/returns/purchases")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAnyAuthority('PERM_MANAGE_RETURNS', 'PERM_APPROVE_RETURNS')")
    public ResponseEntity<ApiResponse<PagedResponse<ReturnAndOrderExtDtos.PurchaseReturnDto>>> listPurchaseReturns(
            @RequestParam(required = false) Long supplierId,
            @RequestParam(required = false) PurchaseReturnStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Purchase returns retrieved",
                returnService.searchPurchaseReturns(supplierId, status, search, page, size)
        ));
    }

    @PostMapping("/admin/returns/purchases/{id}/complete")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_APPROVE_RETURNS')")
    public ResponseEntity<ApiResponse<ReturnAndOrderExtDtos.PurchaseReturnDto>> completePurchaseReturn(
            @PathVariable Long id,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Purchase return completed and supplier credit posted",
                returnService.approveAndCompletePurchaseReturn(id, SecurityUtils.getCurrentUserId(), httpRequest)
        ));
    }
}
