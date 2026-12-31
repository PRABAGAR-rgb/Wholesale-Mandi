package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.report.InventoryDashboardDto;
import com.freshbulk.entity.SupplierProfile;
import com.freshbulk.exception.ForbiddenActionException;
import com.freshbulk.repository.SupplierProfileRepository;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.InventoryReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Inventory Reports", description = "Authorized inventory dashboard metrics and CSV exports")
public class InventoryReportController {

    private final InventoryReportService reportService;
    private final SupplierProfileRepository supplierProfileRepository;

    @GetMapping("/admin/inventory/reports/dashboard")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_VIEW_INVENTORY_REPORTS')")
    @Operation(summary = "Get platform inventory dashboard metrics")
    public ResponseEntity<ApiResponse<InventoryDashboardDto>> getAdminDashboard(
            @RequestParam(required = false) Long supplierId
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Inventory dashboard metrics retrieved",
                reportService.getDashboardMetrics(supplierId, true)
        ));
    }

    @GetMapping("/admin/inventory/reports/export")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_VIEW_INVENTORY_REPORTS')")
    @Operation(summary = "Export inventory batches or wastage report as formula-safe CSV")
    public ResponseEntity<byte[]> exportAdminCsv(
            @RequestParam(defaultValue = "batches") String type,
            @RequestParam(required = false) Long supplierId
    ) {
        String csv = "wastage".equalsIgnoreCase(type)
                ? reportService.exportWastageCsv(supplierId, true)
                : reportService.exportBatchesCsv(supplierId, true);
        String filename = "wastage".equalsIgnoreCase(type)
                ? "freshbulk-wastage-report.csv"
                : "freshbulk-inventory-batches.csv";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csv.getBytes(StandardCharsets.UTF_8));
    }

    @GetMapping("/supplier/inventory/reports/dashboard")
    @PreAuthorize("hasAuthority('ROLE_SUPPLIER_APPROVED') and hasAuthority('PERM_VIEW_OWN_INVENTORY_REPORTS')")
    @Operation(summary = "Get own supplier inventory dashboard metrics")
    public ResponseEntity<ApiResponse<InventoryDashboardDto>> getSupplierDashboardMetrics() {
        Long supplierId = currentSupplierProfileId();
        return ResponseEntity.ok(ApiResponse.ok(
                "Supplier inventory report retrieved",
                reportService.getDashboardMetrics(supplierId, true)
        ));
    }

    @GetMapping("/supplier/inventory/reports/export")
    @PreAuthorize("hasAuthority('ROLE_SUPPLIER_APPROVED') and hasAuthority('PERM_VIEW_OWN_INVENTORY_REPORTS')")
    @Operation(summary = "Export own supplier inventory or wastage CSV")
    public ResponseEntity<byte[]> exportSupplierCsv(
            @RequestParam(defaultValue = "batches") String type
    ) {
        Long supplierId = currentSupplierProfileId();
        String csv = "wastage".equalsIgnoreCase(type)
                ? reportService.exportWastageCsv(supplierId, true)
                : reportService.exportBatchesCsv(supplierId, true);
        String filename = "wastage".equalsIgnoreCase(type)
                ? "supplier-wastage-report.csv"
                : "supplier-inventory-batches.csv";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csv.getBytes(StandardCharsets.UTF_8));
    }

    private Long currentSupplierProfileId() {
        Long userId = SecurityUtils.getCurrentUserId();
        return supplierProfileRepository.findByUserId(userId)
                .map(SupplierProfile::getId)
                .orElseThrow(() -> new ForbiddenActionException("Approved supplier profile is required"));
    }
}
