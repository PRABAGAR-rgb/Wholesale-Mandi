package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.erp.BusinessReportDtos;
import com.freshbulk.dto.erp.BusinessSettingsDto;
import com.freshbulk.dto.erp.BusinessSettingsUpdateRequest;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.BusinessReportService;
import com.freshbulk.service.BusinessSettingsService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Business Dashboard, Reports & Settings", description = "ERP overview metrics, P&L reports, stock valuation, CSV exports, and business settings")
public class BusinessDashboardAndReportController {

    private final BusinessReportService reportService;
    private final BusinessSettingsService settingsService;

    @GetMapping("/admin/business-dashboard")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAnyAuthority('PERM_VIEW_FINANCIAL_REPORTS', 'PERM_VIEW_PLATFORM_REPORTS')")
    public ResponseEntity<ApiResponse<BusinessReportDtos.BusinessDashboardDto>> getBusinessDashboard(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Business dashboard metrics loaded",
                reportService.getBusinessDashboard(fromDate, toDate)
        ));
    }

    @GetMapping("/admin/business-reports/profit-loss")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_VIEW_FINANCIAL_REPORTS')")
    public ResponseEntity<ApiResponse<BusinessReportDtos.ProfitLossReportDto>> getProfitLoss(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Profit and loss report generated",
                reportService.getProfitAndLossReport(fromDate, toDate)
        ));
    }

    @GetMapping("/admin/business-reports/profit-loss/export")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_EXPORT_BUSINESS_REPORTS')")
    public ResponseEntity<byte[]> exportProfitLossCsv(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            HttpServletRequest request
    ) {
        String csv = reportService.exportProfitAndLossCsv(fromDate, toDate, SecurityUtils.getCurrentUserId(), request);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=freshbulk-profit-loss.csv")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csv.getBytes(StandardCharsets.UTF_8));
    }

    @GetMapping("/admin/business-reports/stock-valuation")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_VIEW_FINANCIAL_REPORTS')")
    public ResponseEntity<ApiResponse<List<BusinessReportDtos.StockValuationRowDto>>> getStockValuation() {
        return ResponseEntity.ok(ApiResponse.ok("Stock valuation generated", reportService.getStockValuationReport()));
    }

    @GetMapping("/admin/business-reports/quotations")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAnyAuthority('PERM_VIEW_FINANCIAL_REPORTS', 'PERM_MANAGE_QUOTATIONS')")
    public ResponseEntity<ApiResponse<BusinessReportDtos.QuotationConversionSummaryDto>> getQuotationConversion() {
        return ResponseEntity.ok(ApiResponse.ok("Quotation conversion report generated", reportService.getQuotationConversionSummary()));
    }

    @GetMapping("/super-admin/erp-audit-logs")
    @PreAuthorize("hasRole('SUPER_ADMIN') and hasAuthority('PERM_VIEW_PLATFORM_REPORTS')")
    public ResponseEntity<ApiResponse<PagedResponse<BusinessReportDtos.ErpAuditLogDto>>> getErpAuditLogs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok("ERP audit logs retrieved", reportService.getErpAuditLogs(page, size)));
    }

    @GetMapping("/super-admin/business-settings")
    @PreAuthorize("hasRole('SUPER_ADMIN') and hasAuthority('PERM_MANAGE_BUSINESS_SETTINGS')")
    public ResponseEntity<ApiResponse<BusinessSettingsDto>> getBusinessSettings() {
        return ResponseEntity.ok(ApiResponse.ok("Business settings retrieved", settingsService.getSettingsDto()));
    }

    @PutMapping("/super-admin/business-settings")
    @PreAuthorize("hasRole('SUPER_ADMIN') and hasAuthority('PERM_MANAGE_BUSINESS_SETTINGS')")
    public ResponseEntity<ApiResponse<BusinessSettingsDto>> updateBusinessSettings(
            @Valid @RequestBody BusinessSettingsUpdateRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Business settings updated",
                settingsService.updateSettings(request, SecurityUtils.getCurrentUserId(), httpRequest)
        ));
    }
}
