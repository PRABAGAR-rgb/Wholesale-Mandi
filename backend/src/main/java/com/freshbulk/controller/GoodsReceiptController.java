package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.erp.PurchaseDtos;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.GoodsReceiptService;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/admin/goods-receipts")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_RECEIVE_GOODS')")
@Tag(name = "Goods Receipts (GRN)", description = "Inspection-driven vegetable stock receipt and supplier payable recognition")
public class GoodsReceiptController {

    private final GoodsReceiptService goodsReceiptService;

    @PostMapping
    @Operation(summary = "Record a Goods Receipt Note (GRN) with accepted/rejected quantities and batch creation")
    public ResponseEntity<ApiResponse<PurchaseDtos.GoodsReceiptDto>> createGrn(
            @Valid @RequestBody PurchaseDtos.CreateGrnRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(
                        "Goods receipt recorded and accepted stock added to inventory",
                        goodsReceiptService.recordGoodsReceipt(request, SecurityUtils.getCurrentUserId(), httpRequest)
                ));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PagedResponse<PurchaseDtos.GoodsReceiptDto>>> listGrns(
            @RequestParam(required = false) Long supplierId,
            @RequestParam(required = false) Long purchaseOrderId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Goods receipts retrieved",
                goodsReceiptService.searchGoodsReceipts(supplierId, purchaseOrderId, fromDate, toDate, search, page, size)
        ));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<PurchaseDtos.GoodsReceiptDto>> getGrn(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("Goods receipt retrieved", goodsReceiptService.getGoodsReceipt(id, null)));
    }
}
