package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.inventory.InventoryAlertDto;
import com.freshbulk.dto.inventory.InventoryBatchDto;
import com.freshbulk.dto.inventory.InventoryMovementDto;
import com.freshbulk.dto.inventory.InventorySummaryDto;
import com.freshbulk.dto.inventory.StockAdjustmentRequest;
import com.freshbulk.dto.inventory.StockReceiveRequest;
import com.freshbulk.dto.inventory.WastageRecordDto;
import com.freshbulk.dto.inventory.WastageRecordRequest;
import com.freshbulk.dto.market.MarketPriceItemDto;
import com.freshbulk.dto.market.PriceHistoryPointDto;
import com.freshbulk.dto.pricing.BulkPricingTierRequest;
import com.freshbulk.dto.pricing.PriceUpdateRequest;
import com.freshbulk.dto.product.BulkPricingTierDto;
import com.freshbulk.dto.product.ProductImageDto;
import com.freshbulk.dto.product.ProductImageReorderRequest;
import com.freshbulk.dto.product.ProductManagementDto;
import com.freshbulk.dto.product.ProductSaveRequest;
import com.freshbulk.dto.product.ProductStatusUpdateRequest;
import com.freshbulk.entity.SupplierProfile;
import com.freshbulk.enums.AlertStatus;
import com.freshbulk.enums.BatchStatus;
import com.freshbulk.enums.InventoryAlertType;
import com.freshbulk.enums.InventoryMovementType;
import com.freshbulk.enums.ProductStatus;
import com.freshbulk.enums.WastageReason;
import com.freshbulk.exception.ForbiddenActionException;
import com.freshbulk.repository.SupplierProfileRepository;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.InventoryAlertService;
import com.freshbulk.service.InventoryManagementService;
import com.freshbulk.service.PricingManagementService;
import com.freshbulk.service.ProductImageService;
import com.freshbulk.service.ProductManagementService;
import com.freshbulk.service.WastageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/supplier")
@PreAuthorize("hasAuthority('ROLE_SUPPLIER_APPROVED')")
@RequiredArgsConstructor
@Tag(name = "Supplier Products & Inventory", description = "Ownership-isolated product, inventory, and pricing APIs for approved suppliers")
public class SupplierProductController {

    private final SupplierProfileRepository supplierProfileRepository;
    private final ProductManagementService productManagementService;
    private final ProductImageService productImageService;
    private final InventoryManagementService inventoryManagementService;
    private final InventoryAlertService alertService;
    private final WastageService wastageService;
    private final PricingManagementService pricingManagementService;

    private Long currentSupplierProfileId() {
        Long userId = SecurityUtils.getCurrentUserId();
        return supplierProfileRepository.findByUserId(userId)
                .map(SupplierProfile::getId)
                .orElseThrow(() -> new ForbiddenActionException("Approved supplier profile is required"));
    }

    @GetMapping("/products")
    @PreAuthorize("hasAuthority('PERM_MANAGE_OWN_PRODUCTS')")
    @Operation(summary = "List supplier's own products")
    public ResponseEntity<ApiResponse<PagedResponse<ProductManagementDto>>> listOwnProducts(
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) ProductStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        Long supplierId = currentSupplierProfileId();
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.desc("id")));
        return ResponseEntity.ok(ApiResponse.ok(
                "Supplier products retrieved",
                productManagementService.listProducts(supplierId, categoryId, status, search, pageable)
        ));
    }

    @PostMapping("/products")
    @PreAuthorize("hasAuthority('PERM_MANAGE_OWN_PRODUCTS')")
    @Operation(summary = "Create a new vegetable listing owned by the authenticated supplier")
    public ResponseEntity<ApiResponse<ProductManagementDto>> createOwnProduct(
            @Valid @RequestBody ProductSaveRequest requestDto,
            HttpServletRequest request
    ) {
        Long supplierId = currentSupplierProfileId();
        ProductManagementDto created = productManagementService.createProduct(
                requestDto, SecurityUtils.getCurrentUserId(), false, supplierId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Product created successfully", created));
    }

    @GetMapping("/products/{id}")
    @PreAuthorize("hasAuthority('PERM_MANAGE_OWN_PRODUCTS')")
    @Operation(summary = "Get own product details")
    public ResponseEntity<ApiResponse<ProductManagementDto>> getOwnProduct(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Product retrieved",
                productManagementService.getProduct(id, currentSupplierProfileId())
        ));
    }

    @PutMapping("/products/{id}")
    @PreAuthorize("hasAuthority('PERM_MANAGE_OWN_PRODUCTS')")
    @Operation(summary = "Update own product details")
    public ResponseEntity<ApiResponse<ProductManagementDto>> updateOwnProduct(
            @PathVariable Long id,
            @Valid @RequestBody ProductSaveRequest requestDto,
            HttpServletRequest request
    ) {
        Long supplierId = currentSupplierProfileId();
        ProductManagementDto updated = productManagementService.updateProduct(
                id, requestDto, SecurityUtils.getCurrentUserId(), false, supplierId, request);
        return ResponseEntity.ok(ApiResponse.ok("Product updated successfully", updated));
    }

    @PatchMapping("/products/{id}/status")
    @PreAuthorize("hasAuthority('PERM_MANAGE_OWN_PRODUCTS')")
    @Operation(summary = "Deactivate, archive, or reactivate an already-approved own product")
    public ResponseEntity<ApiResponse<ProductManagementDto>> updateOwnStatus(
            @PathVariable Long id,
            @Valid @RequestBody ProductStatusUpdateRequest statusReq,
            HttpServletRequest request
    ) {
        Long supplierId = currentSupplierProfileId();
        ProductManagementDto updated = productManagementService.updateProductStatus(
                id, statusReq.getStatus(), statusReq.getReason(), SecurityUtils.getCurrentUserId(), false, supplierId, request);
        return ResponseEntity.ok(ApiResponse.ok("Product status updated", updated));
    }

    @PostMapping("/products/{id}/submit")
    @PreAuthorize("hasAuthority('PERM_MANAGE_OWN_PRODUCTS')")
    @Operation(summary = "Submit a draft or rejected product for administrator approval")
    public ResponseEntity<ApiResponse<ProductManagementDto>> submitForApproval(
            @PathVariable Long id,
            HttpServletRequest request
    ) {
        Long supplierId = currentSupplierProfileId();
        ProductManagementDto submitted = productManagementService.submitForApproval(
                id, supplierId, SecurityUtils.getCurrentUserId(), request);
        return ResponseEntity.ok(ApiResponse.ok("Product submitted for approval", submitted));
    }

    @PostMapping(value = "/products/{id}/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('PERM_MANAGE_OWN_PRODUCTS')")
    @Operation(summary = "Upload product image for own vegetable")
    public ResponseEntity<ApiResponse<ProductImageDto>> uploadOwnImage(
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) String altText,
            @RequestParam(defaultValue = "false") boolean primary,
            HttpServletRequest request
    ) {
        Long supplierId = currentSupplierProfileId();
        ProductImageDto dto = productImageService.uploadImage(
                id, file, altText, primary, SecurityUtils.getCurrentUserId(), supplierId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Product image uploaded", dto));
    }

    @PatchMapping("/products/{id}/images/order")
    @PreAuthorize("hasAuthority('PERM_MANAGE_OWN_PRODUCTS')")
    @Operation(summary = "Reorder or mark primary image for own product")
    public ResponseEntity<ApiResponse<List<ProductImageDto>>> reorderOwnImages(
            @PathVariable Long id,
            @RequestBody ProductImageReorderRequest req
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Product images updated",
                productImageService.reorderAndSetPrimary(id, req, SecurityUtils.getCurrentUserId(), currentSupplierProfileId())
        ));
    }

    @DeleteMapping("/products/{id}/images/{imageId}")
    @PreAuthorize("hasAuthority('PERM_MANAGE_OWN_PRODUCTS')")
    @Operation(summary = "Delete image from own product")
    public ResponseEntity<ApiResponse<Void>> deleteOwnImage(
            @PathVariable Long id,
            @PathVariable Long imageId,
            HttpServletRequest request
    ) {
        productImageService.deleteImage(id, imageId, SecurityUtils.getCurrentUserId(), currentSupplierProfileId(), request);
        return ResponseEntity.ok(ApiResponse.ok("Product image deleted", null));
    }

    @GetMapping("/inventory")
    @PreAuthorize("hasAuthority('PERM_MANAGE_OWN_INVENTORY')")
    @Operation(summary = "List own supplier product inventory summaries")
    public ResponseEntity<ApiResponse<PagedResponse<InventorySummaryDto>>> getOwnInventory(
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String stockFilter,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by("name").ascending());
        return ResponseEntity.ok(ApiResponse.ok(
                "Supplier inventory retrieved",
                inventoryManagementService.getInventorySummaries(currentSupplierProfileId(), categoryId, search, stockFilter, pageable)
        ));
    }

    @GetMapping("/inventory/batches")
    @PreAuthorize("hasAuthority('PERM_MANAGE_OWN_INVENTORY')")
    @Operation(summary = "List own inventory batches")
    public ResponseEntity<ApiResponse<Page<InventoryBatchDto>>> listOwnBatches(
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) BatchStatus status,
            @RequestParam(required = false) String search,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Supplier batches retrieved",
                inventoryManagementService.searchBatches(currentSupplierProfileId(), productId, status, search, true, pageable)
        ));
    }

    @GetMapping("/inventory/movements")
    @PreAuthorize("hasAuthority('PERM_MANAGE_OWN_INVENTORY')")
    @Operation(summary = "List stock movement ledger for own inventory")
    public ResponseEntity<ApiResponse<Page<InventoryMovementDto>>> listOwnMovements(
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) Long batchId,
            @RequestParam(required = false) InventoryMovementType movementType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant toDate,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Stock movements retrieved",
                inventoryManagementService.searchMovements(
                        currentSupplierProfileId(), productId, batchId, movementType, fromDate, toDate, pageable)
        ));
    }

    @PostMapping("/inventory/stock-in")
    @PreAuthorize("hasAuthority('PERM_MANAGE_OWN_INVENTORY')")
    @Operation(summary = "Receive stock batch into own inventory")
    public ResponseEntity<ApiResponse<InventoryBatchDto>> receiveOwnStock(
            @Valid @RequestBody StockReceiveRequest req,
            HttpServletRequest request
    ) {
        InventoryBatchDto batch = inventoryManagementService.receiveStock(
                req, SecurityUtils.getCurrentUserId(), currentSupplierProfileId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Stock received successfully", batch));
    }

    @PostMapping("/inventory/adjustments")
    @PreAuthorize("hasAuthority('PERM_MANAGE_OWN_INVENTORY')")
    @Operation(summary = "Adjust own inventory batch quantity")
    public ResponseEntity<ApiResponse<InventoryBatchDto>> adjustOwnStock(
            @Valid @RequestBody StockAdjustmentRequest req,
            HttpServletRequest request
    ) {
        InventoryBatchDto batch = inventoryManagementService.adjustStock(
                req, SecurityUtils.getCurrentUserId(), currentSupplierProfileId(), request);
        return ResponseEntity.ok(ApiResponse.ok("Stock adjusted successfully", batch));
    }

    @GetMapping("/inventory/alerts")
    @PreAuthorize("hasAuthority('PERM_MANAGE_OWN_INVENTORY')")
    @Operation(summary = "List low-stock, out-of-stock, and expiry alerts for own inventory")
    public ResponseEntity<ApiResponse<Page<InventoryAlertDto>>> getOwnAlerts(
            @RequestParam(required = false) InventoryAlertType alertType,
            @RequestParam(required = false) AlertStatus alertStatus,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Inventory alerts retrieved",
                alertService.searchAlerts(currentSupplierProfileId(), alertType, alertStatus, pageable)
        ));
    }

    @PatchMapping("/inventory/alerts/{id}")
    @PreAuthorize("hasAuthority('PERM_MANAGE_OWN_INVENTORY')")
    @Operation(summary = "Acknowledge or resolve own inventory alert")
    public ResponseEntity<ApiResponse<InventoryAlertDto>> updateOwnAlert(
            @PathVariable Long id,
            @RequestParam AlertStatus status
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Inventory alert updated",
                alertService.updateAlertStatus(id, status, currentSupplierProfileId(), SecurityUtils.getCurrentUserId())
        ));
    }

    @PostMapping("/inventory/wastage")
    @PreAuthorize("hasAuthority('PERM_MANAGE_OWN_INVENTORY')")
    @Operation(summary = "Record wastage against own inventory batch")
    public ResponseEntity<ApiResponse<WastageRecordDto>> recordOwnWastage(
            @Valid @RequestBody WastageRecordRequest req,
            HttpServletRequest request
    ) {
        WastageRecordDto dto = wastageService.recordWastage(
                req, SecurityUtils.getCurrentUserId(), currentSupplierProfileId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Wastage recorded successfully", dto));
    }

    @GetMapping("/inventory/wastage")
    @PreAuthorize("hasAuthority('PERM_MANAGE_OWN_INVENTORY')")
    @Operation(summary = "Search wastage records for own inventory")
    public ResponseEntity<ApiResponse<Page<WastageRecordDto>>> getOwnWastage(
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) WastageReason reason,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Wastage records retrieved",
                wastageService.searchWastage(currentSupplierProfileId(), productId, reason, fromDate, toDate, true, pageable)
        ));
    }

    @PostMapping("/products/{id}/prices")
    @PreAuthorize("hasAuthority('PERM_UPDATE_OWN_PRICES')")
    @Operation(summary = "Update wholesale price for own product")
    public ResponseEntity<ApiResponse<MarketPriceItemDto>> updateOwnPrice(
            @PathVariable Long id,
            @Valid @RequestBody PriceUpdateRequest req,
            HttpServletRequest request
    ) {
        MarketPriceItemDto updated = pricingManagementService.updateProductPrice(
                id, req, SecurityUtils.getCurrentUserId(), currentSupplierProfileId(), request);
        return ResponseEntity.ok(ApiResponse.ok("Product price updated", updated));
    }

    @GetMapping("/products/{id}/price-history")
    @PreAuthorize("hasAuthority('PERM_UPDATE_OWN_PRICES')")
    @Operation(summary = "Get price history for own product")
    public ResponseEntity<ApiResponse<Page<PriceHistoryPointDto>>> getOwnPriceHistory(
            @PathVariable Long id,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Price history retrieved",
                pricingManagementService.getPriceHistory(id, null, null, currentSupplierProfileId(), pageable)
        ));
    }

    @GetMapping("/products/{id}/bulk-pricing")
    @PreAuthorize("hasAuthority('PERM_MANAGE_OWN_PRODUCTS')")
    @Operation(summary = "Get bulk pricing tiers for own product")
    public ResponseEntity<ApiResponse<List<BulkPricingTierDto>>> getOwnBulkTiers(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Bulk pricing tiers retrieved",
                pricingManagementService.getBulkPricingTiers(id, currentSupplierProfileId())
        ));
    }

    @PutMapping("/products/{id}/bulk-pricing")
    @PreAuthorize("hasAuthority('PERM_MANAGE_OWN_PRODUCTS')")
    @Operation(summary = "Replace bulk pricing tiers for own product")
    public ResponseEntity<ApiResponse<List<BulkPricingTierDto>>> replaceOwnBulkTiers(
            @PathVariable Long id,
            @Valid @RequestBody List<BulkPricingTierRequest> tiers,
            HttpServletRequest request
    ) {
        List<BulkPricingTierDto> updated = pricingManagementService.replaceBulkPricingTiers(
                id, tiers, SecurityUtils.getCurrentUserId(), currentSupplierProfileId(), request);
        return ResponseEntity.ok(ApiResponse.ok("Bulk pricing tiers saved", updated));
    }
}
