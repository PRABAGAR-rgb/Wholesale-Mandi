package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.erp.PurchaseDtos;
import com.freshbulk.enums.PurchaseStatus;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.PurchaseService;
import com.freshbulk.service.SupplierPerformanceService;
import io.swagger.v3.oas.annotations.Operation;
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
import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/purchases")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
@Tag(name = "Purchase Management", description = "Supplier purchase orders, approvals, and procurement reports")
public class PurchaseController {

    private final PurchaseService purchaseService;
    private final SupplierPerformanceService supplierPerformanceService;

    @PostMapping
    @PreAuthorize("hasAuthority('PERM_MANAGE_PURCHASES')")
    @Operation(summary = "Create a wholesale supplier purchase request or purchase order")
    public ResponseEntity<ApiResponse<PurchaseDtos.PurchaseOrderDto>> createPurchase(
            @Valid @RequestBody PurchaseDtos.CreatePurchaseRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(
                        "Purchase order created",
                        purchaseService.createPurchaseOrder(request, SecurityUtils.getCurrentUserId(), httpRequest)
                ));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PERM_MANAGE_PURCHASES')")
    @Operation(summary = "Search purchase orders with pagination and filters")
    public ResponseEntity<ApiResponse<PagedResponse<PurchaseDtos.PurchaseOrderDto>>> listPurchases(
            @RequestParam(required = false) Long supplierId,
            @RequestParam(required = false) PurchaseStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Purchase orders retrieved",
                purchaseService.searchPurchaseOrders(supplierId, status, fromDate, toDate, search, page, size)
        ));
    }

    @GetMapping("/reports")
    @PreAuthorize("hasAnyAuthority('PERM_MANAGE_PURCHASES', 'PERM_VIEW_FINANCIAL_REPORTS')")
    @Operation(summary = "Generate procurement and supplier purchase performance report")
    public ResponseEntity<ApiResponse<PurchaseDtos.PurchaseReportDto>> getPurchaseReport(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Purchase report generated",
                supplierPerformanceService.generatePurchaseReport(fromDate, toDate)
        ));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('PERM_MANAGE_PURCHASES')")
    public ResponseEntity<ApiResponse<PurchaseDtos.PurchaseOrderDto>> getPurchase(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("Purchase order retrieved", purchaseService.getPurchaseOrder(id)));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('PERM_MANAGE_PURCHASES')")
    public ResponseEntity<ApiResponse<PurchaseDtos.PurchaseOrderDto>> updatePurchase(
            @PathVariable Long id,
            @Valid @RequestBody PurchaseDtos.CreatePurchaseRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Purchase order updated",
                purchaseService.updatePurchaseOrder(id, request, SecurityUtils.getCurrentUserId(), httpRequest)
        ));
    }

    @PostMapping("/{id}/submit")
    @PreAuthorize("hasAuthority('PERM_MANAGE_PURCHASES')")
    public ResponseEntity<ApiResponse<PurchaseDtos.PurchaseOrderDto>> submitPurchase(
            @PathVariable Long id,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Purchase order submitted",
                purchaseService.submitPurchaseOrder(id, SecurityUtils.getCurrentUserId(), httpRequest)
        ));
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAuthority('PERM_APPROVE_PURCHASES')")
    public ResponseEntity<ApiResponse<PurchaseDtos.PurchaseOrderDto>> approvePurchase(
            @PathVariable Long id,
            @RequestBody(required = false) PurchaseDtos.ApprovalActionRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Purchase order approved",
                purchaseService.approvePurchaseOrder(id, request, SecurityUtils.getCurrentUserId(), httpRequest)
        ));
    }

    @PostMapping("/{id}/send")
    @PreAuthorize("hasAuthority('PERM_MANAGE_PURCHASES')")
    public ResponseEntity<ApiResponse<PurchaseDtos.PurchaseOrderDto>> sendToSupplier(
            @PathVariable Long id,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Purchase order sent to supplier",
                purchaseService.sendToSupplier(id, SecurityUtils.getCurrentUserId(), httpRequest)
        ));
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAuthority('PERM_APPROVE_PURCHASES')")
    public ResponseEntity<ApiResponse<PurchaseDtos.PurchaseOrderDto>> rejectPurchase(
            @PathVariable Long id,
            @Valid @RequestBody PurchaseDtos.ApprovalActionRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Purchase order rejected",
                purchaseService.rejectPurchaseOrder(id, request, SecurityUtils.getCurrentUserId(), httpRequest)
        ));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAuthority('PERM_MANAGE_PURCHASES')")
    public ResponseEntity<ApiResponse<PurchaseDtos.PurchaseOrderDto>> cancelPurchase(
            @PathVariable Long id,
            @RequestBody(required = false) PurchaseDtos.ApprovalActionRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Purchase order cancelled",
                purchaseService.cancelPurchaseOrder(id, request, SecurityUtils.getCurrentUserId(), httpRequest)
        ));
    }

    @GetMapping("/{id}/history")
    @PreAuthorize("hasAuthority('PERM_MANAGE_PURCHASES')")
    public ResponseEntity<ApiResponse<List<PurchaseDtos.PurchaseHistoryDto>>> getHistory(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("Purchase history retrieved", purchaseService.getPurchaseHistory(id)));
    }
}
