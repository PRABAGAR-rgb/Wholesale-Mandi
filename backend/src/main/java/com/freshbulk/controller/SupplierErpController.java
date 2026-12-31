package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.erp.FinanceDtos;
import com.freshbulk.dto.erp.PurchaseDtos;
import com.freshbulk.entity.SupplierProfile;
import com.freshbulk.enums.PaymentPartyType;
import com.freshbulk.enums.PurchaseStatus;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.repository.SupplierProfileRepository;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.BusinessPaymentService;
import com.freshbulk.service.GoodsReceiptService;
import com.freshbulk.service.PurchaseService;
import com.freshbulk.service.SupplierLedgerService;
import com.freshbulk.service.SupplierPerformanceService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/supplier")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('ROLE_SUPPLIER_APPROVED')")
@Tag(name = "Supplier ERP Workspace", description = "Approved supplier's own purchase orders, GRNs, payable ledger, payments, and performance")
public class SupplierErpController {

    private final SupplierProfileRepository supplierProfileRepository;
    private final PurchaseService purchaseService;
    private final GoodsReceiptService goodsReceiptService;
    private final SupplierLedgerService supplierLedgerService;
    private final BusinessPaymentService paymentService;
    private final SupplierPerformanceService supplierPerformanceService;

    private Long resolveSupplierId() {
        SupplierProfile sp = supplierProfileRepository.findByUserId(SecurityUtils.getCurrentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Supplier profile not found"));
        return sp.getId();
    }

    @GetMapping("/purchase-orders")
    public ResponseEntity<ApiResponse<PagedResponse<PurchaseDtos.PurchaseOrderDto>>> getOwnPurchaseOrders(
            @RequestParam(required = false) PurchaseStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Supplier purchase orders retrieved",
                purchaseService.searchPurchaseOrders(resolveSupplierId(), status, null, null, search, page, size)
        ));
    }

    @GetMapping("/goods-receipts")
    public ResponseEntity<ApiResponse<PagedResponse<PurchaseDtos.GoodsReceiptDto>>> getOwnGoodsReceipts(
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Supplier goods receipts retrieved",
                goodsReceiptService.searchGoodsReceipts(resolveSupplierId(), null, null, null, search, page, size)
        ));
    }

    @GetMapping("/goods-receipts/{id}")
    public ResponseEntity<ApiResponse<PurchaseDtos.GoodsReceiptDto>> getOwnGrnDetails(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Goods receipt retrieved",
                goodsReceiptService.getGoodsReceipt(id, resolveSupplierId())
        ));
    }

    @GetMapping("/ledger")
    @PreAuthorize("hasAuthority('PERM_VIEW_SUPPLIER_LEDGER')")
    public ResponseEntity<ApiResponse<FinanceDtos.SupplierLedgerSummaryDto>> getOwnLedger() {
        return ResponseEntity.ok(ApiResponse.ok(
                "Supplier payable ledger retrieved",
                supplierLedgerService.getSupplierLedgerSummary(resolveSupplierId())
        ));
    }

    @GetMapping("/payments")
    @PreAuthorize("hasAuthority('PERM_VIEW_SUPPLIER_LEDGER')")
    public ResponseEntity<ApiResponse<PagedResponse<FinanceDtos.BusinessPaymentDto>>> getOwnPayments(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Supplier payments retrieved",
                paymentService.searchPayments(PaymentPartyType.SUPPLIER, null, resolveSupplierId(), null, null, null, null, page, size)
        ));
    }

    @GetMapping("/performance")
    public ResponseEntity<ApiResponse<PurchaseDtos.SupplierPerformanceDto>> getOwnPerformance() {
        return ResponseEntity.ok(ApiResponse.ok(
                "Supplier performance retrieved",
                supplierPerformanceService.calculateSupplierPerformance(resolveSupplierId())
        ));
    }
}
