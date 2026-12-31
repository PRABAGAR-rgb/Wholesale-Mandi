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
import com.freshbulk.enums.AlertStatus;
import com.freshbulk.enums.BatchStatus;
import com.freshbulk.enums.InventoryAlertType;
import com.freshbulk.enums.InventoryMovementType;
import com.freshbulk.enums.WastageReason;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.InventoryAlertService;
import com.freshbulk.service.InventoryExpiryService;
import com.freshbulk.service.InventoryManagementService;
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
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin/inventory")
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
@Tag(name = "Admin Inventory", description = "Administrative batch stock, movement ledger, expiry, alerts, and wastage APIs")
public class InventoryController {

    private final InventoryManagementService inventoryManagementService;
    private final InventoryAlertService alertService;
    private final InventoryExpiryService expiryService;
    private final WastageService wastageService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_MANAGE_INVENTORY')")
    @Operation(summary = "List product inventory summaries")
    public ResponseEntity<ApiResponse<PagedResponse<InventorySummaryDto>>> listInventory(
            @RequestParam(required = false) Long supplierId,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String stockFilter,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by("name").ascending());
        return ResponseEntity.ok(ApiResponse.ok(
                "Inventory retrieved",
                inventoryManagementService.getInventorySummaries(supplierId, categoryId, search, stockFilter, pageable)
        ));
    }

    @GetMapping("/low-stock")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_MANAGE_INVENTORY')")
    @Operation(summary = "List products at or below low-stock threshold")
    public ResponseEntity<ApiResponse<PagedResponse<InventorySummaryDto>>> getLowStock(
            @RequestParam(required = false) Long supplierId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by("name").ascending());
        return ResponseEntity.ok(ApiResponse.ok(
                "Low-stock products retrieved",
                inventoryManagementService.getInventorySummaries(supplierId, null, null, "LOW_STOCK", pageable)
        ));
    }

    @GetMapping("/out-of-stock")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_MANAGE_INVENTORY')")
    @Operation(summary = "List out-of-stock products")
    public ResponseEntity<ApiResponse<PagedResponse<InventorySummaryDto>>> getOutOfStock(
            @RequestParam(required = false) Long supplierId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by("name").ascending());
        return ResponseEntity.ok(ApiResponse.ok(
                "Out-of-stock products retrieved",
                inventoryManagementService.getInventorySummaries(supplierId, null, null, "OUT_OF_STOCK", pageable)
        ));
    }

    @GetMapping("/batches")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_MANAGE_INVENTORY')")
    @Operation(summary = "Search inventory batches")
    public ResponseEntity<ApiResponse<Page<InventoryBatchDto>>> listBatches(
            @RequestParam(required = false) Long supplierId,
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) BatchStatus status,
            @RequestParam(required = false) String search,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Inventory batches retrieved",
                inventoryManagementService.searchBatches(supplierId, productId, status, search, true, pageable)
        ));
    }

    @GetMapping("/{productId:\\d+}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_MANAGE_INVENTORY')")
    @Operation(summary = "Get batches for a specific product")
    public ResponseEntity<ApiResponse<Page<InventoryBatchDto>>> getProductBatches(
            @PathVariable Long productId,
            @PageableDefault(size = 30) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Product batches retrieved",
                inventoryManagementService.searchBatches(null, productId, null, null, true, pageable)
        ));
    }

    @PostMapping({"/batches", "/stock-in"})
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_MANAGE_INVENTORY')")
    @Operation(summary = "Receive stock into a new inventory batch")
    public ResponseEntity<ApiResponse<InventoryBatchDto>> receiveStock(
            @Valid @RequestBody StockReceiveRequest req,
            HttpServletRequest request
    ) {
        InventoryBatchDto batch = inventoryManagementService.receiveStock(
                req, SecurityUtils.getCurrentUserId(), null, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Stock batch received successfully", batch));
    }

    @PostMapping("/adjustments")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_MANAGE_INVENTORY')")
    @Operation(summary = "Perform transactional stock adjustment with mandatory reason")
    public ResponseEntity<ApiResponse<InventoryBatchDto>> adjustStock(
            @Valid @RequestBody StockAdjustmentRequest req,
            HttpServletRequest request
    ) {
        InventoryBatchDto updated = inventoryManagementService.adjustStock(
                req, SecurityUtils.getCurrentUserId(), null, request);
        return ResponseEntity.ok(ApiResponse.ok("Stock adjusted successfully", updated));
    }

    @GetMapping("/movements")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_MANAGE_INVENTORY')")
    @Operation(summary = "Search immutable stock movement ledger")
    public ResponseEntity<ApiResponse<Page<InventoryMovementDto>>> listMovements(
            @RequestParam(required = false) Long supplierId,
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) Long batchId,
            @RequestParam(required = false) InventoryMovementType movementType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant toDate,
            @PageableDefault(size = 25) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Stock movements retrieved",
                inventoryManagementService.searchMovements(
                        supplierId, productId, batchId, movementType, fromDate, toDate, pageable)
        ));
    }

    @GetMapping("/expiring")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_MANAGE_INVENTORY')")
    @Operation(summary = "List batches nearing expiry")
    public ResponseEntity<ApiResponse<List<InventoryBatchDto>>> listExpiringBatches(
            @RequestParam(required = false) Long supplierId,
            @RequestParam(required = false) Integer days
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Expiring batches retrieved",
                inventoryManagementService.getExpiringSoonBatches(supplierId, days, true)
        ));
    }

    @PostMapping("/expiry-sweep")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_MANAGE_INVENTORY')")
    @Operation(summary = "Trigger perishable batch expiry sweep and expiring-soon alerts")
    public ResponseEntity<ApiResponse<Map<String, Object>>> runExpirySweep() {
        var summary = expiryService.processExpiryAndAlerts();
        return ResponseEntity.ok(ApiResponse.ok(
                "Expiry sweep completed",
                Map.of(
                        "expiredBatchesProcessed", summary.expiredBatchesProcessed(),
                        "expiringSoonAlertsCreated", summary.expiringSoonAlertsCreated()
                )
        ));
    }

    @GetMapping("/alerts")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_MANAGE_INVENTORY')")
    @Operation(summary = "List low-stock, out-of-stock, and expiry alerts")
    public ResponseEntity<ApiResponse<Page<InventoryAlertDto>>> listAlerts(
            @RequestParam(required = false) Long supplierId,
            @RequestParam(required = false) InventoryAlertType alertType,
            @RequestParam(required = false) AlertStatus alertStatus,
            @PageableDefault(size = 25) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Inventory alerts retrieved",
                alertService.searchAlerts(supplierId, alertType, alertStatus, pageable)
        ));
    }

    @PatchMapping("/alerts/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_MANAGE_INVENTORY')")
    @Operation(summary = "Acknowledge or resolve an inventory alert")
    public ResponseEntity<ApiResponse<InventoryAlertDto>> updateAlert(
            @PathVariable Long id,
            @RequestParam AlertStatus status
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Inventory alert updated",
                alertService.updateAlertStatus(id, status, null, SecurityUtils.getCurrentUserId())
        ));
    }

    @PostMapping("/wastage")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_RECORD_WASTAGE')")
    @Operation(summary = "Record vegetable wastage against an inventory batch")
    public ResponseEntity<ApiResponse<WastageRecordDto>> recordWastage(
            @Valid @RequestBody WastageRecordRequest req,
            HttpServletRequest request
    ) {
        WastageRecordDto saved = wastageService.recordWastage(
                req, SecurityUtils.getCurrentUserId(), null, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Wastage recorded successfully", saved));
    }

    @GetMapping("/wastage")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_MANAGE_INVENTORY')")
    @Operation(summary = "Search wastage records")
    public ResponseEntity<ApiResponse<Page<WastageRecordDto>>> listWastage(
            @RequestParam(required = false) Long supplierId,
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) WastageReason reason,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @PageableDefault(size = 25) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Wastage records retrieved",
                wastageService.searchWastage(supplierId, productId, reason, fromDate, toDate, true, pageable)
        ));
    }

    @PostMapping("/wastage/{id}/approve")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_MANAGE_WASTAGE')")
    public ResponseEntity<ApiResponse<WastageRecordDto>> approveWastage(
            @PathVariable Long id,
            @RequestParam(required = false) String notes,
            HttpServletRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Wastage approved and inventory adjusted",
                wastageService.approveWastage(id, notes, SecurityUtils.getCurrentUserId(), request)
        ));
    }

    @PostMapping("/wastage/{id}/reject")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_MANAGE_WASTAGE')")
    public ResponseEntity<ApiResponse<WastageRecordDto>> rejectWastage(
            @PathVariable Long id,
            @RequestParam(required = false) String notes
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Wastage record rejected",
                wastageService.rejectWastage(id, notes, SecurityUtils.getCurrentUserId())
        ));
    }
}
