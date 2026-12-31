package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.delivery.DeliveryPartnerReportDtos;
import com.freshbulk.dto.delivery.DeliveryPartnerReportDtos.CodSettlementFilter;
import com.freshbulk.dto.delivery.DeliveryPartnerReportDtos.DatePreset;
import com.freshbulk.dto.delivery.DeliveryPartnerReportDtos.DeliveryPartnerReportResponseDto;
import com.freshbulk.dto.delivery.DeliveryPartnerReportDtos.DeliveryReportAuditLogDto;
import com.freshbulk.dto.delivery.DeliveryPartnerReportDtos.ReportFilter;
import com.freshbulk.enums.DeliveryStatus;
import com.freshbulk.enums.PaymentMethod;
import com.freshbulk.enums.ReportFormat;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.DeliveryPartnerReportExportService;
import com.freshbulk.service.DeliveryPartnerReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Delivery Partner Reports", description = "Read-only assigned order history, COD settlement reports, multi-format exports, and export audit trail")
public class DeliveryPartnerReportController {

    private final DeliveryPartnerReportService reportService;
    private final DeliveryPartnerReportExportService exportService;

    @GetMapping("/delivery-partner/reports")
    @PreAuthorize("hasAuthority('ROLE_DELIVERY_APPROVED') and (hasAuthority('PERM_UPDATE_ASSIGNED_DELIVERY') or hasAuthority('PERM_RECORD_COD_COLLECTION'))")
    @Operation(summary = "Preview authenticated delivery partner's order & COD settlement report")
    public ResponseEntity<ApiResponse<DeliveryPartnerReportResponseDto>> getMyReport(
            @RequestParam(defaultValue = "ALL_TIME") DatePreset datePreset,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) DeliveryStatus deliveryStatus,
            @RequestParam(required = false) PaymentMethod paymentMethod,
            @RequestParam(defaultValue = "ALL") CodSettlementFilter codSettlementStatus
    ) {
        ReportFilter filter = ReportFilter.builder()
                .datePreset(datePreset)
                .fromDate(fromDate)
                .toDate(toDate)
                .deliveryStatus(deliveryStatus)
                .paymentMethod(paymentMethod)
                .codSettlementStatus(codSettlementStatus)
                .build();
        return ResponseEntity.ok(ApiResponse.ok(
                reportService.buildReportForPartnerUser(SecurityUtils.getCurrentUserId(), filter)
        ));
    }

    @GetMapping("/delivery-partner/reports/export")
    @PreAuthorize("hasAuthority('ROLE_DELIVERY_APPROVED') and (hasAuthority('PERM_UPDATE_ASSIGNED_DELIVERY') or hasAuthority('PERM_RECORD_COD_COLLECTION'))")
    @Operation(summary = "Export authenticated delivery partner's report in PDF, Excel (.xlsx), or CSV")
    public ResponseEntity<byte[]> exportMyReport(
            @RequestParam(defaultValue = "PDF") ReportFormat format,
            @RequestParam(defaultValue = "ALL_TIME") DatePreset datePreset,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) DeliveryStatus deliveryStatus,
            @RequestParam(required = false) PaymentMethod paymentMethod,
            @RequestParam(defaultValue = "ALL") CodSettlementFilter codSettlementStatus,
            HttpServletRequest httpRequest
    ) {
        Long userId = SecurityUtils.getCurrentUserId();
        ReportFilter filter = ReportFilter.builder()
                .datePreset(datePreset)
                .fromDate(fromDate)
                .toDate(toDate)
                .deliveryStatus(deliveryStatus)
                .paymentMethod(paymentMethod)
                .codSettlementStatus(codSettlementStatus)
                .build();
        DeliveryPartnerReportResponseDto report = reportService.buildReportForPartnerUser(userId, filter);
        reportService.recordExportAudit(userId, "DELIVERY_PARTNER", format.name(), report, httpRequest);
        return buildExportResponse(format, report);
    }

    @PostMapping("/delivery-partner/reports/print-audit")
    @PreAuthorize("hasAuthority('ROLE_DELIVERY_APPROVED') and (hasAuthority('PERM_UPDATE_ASSIGNED_DELIVERY') or hasAuthority('PERM_RECORD_COD_COLLECTION'))")
    @Operation(summary = "Record read-only audit log entry when a delivery partner prints their report")
    public ResponseEntity<ApiResponse<Void>> recordMyPrintAudit(
            @RequestParam(defaultValue = "ALL_TIME") DatePreset datePreset,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) DeliveryStatus deliveryStatus,
            @RequestParam(required = false) PaymentMethod paymentMethod,
            @RequestParam(defaultValue = "ALL") CodSettlementFilter codSettlementStatus,
            HttpServletRequest httpRequest
    ) {
        Long userId = SecurityUtils.getCurrentUserId();
        ReportFilter filter = ReportFilter.builder()
                .datePreset(datePreset)
                .fromDate(fromDate)
                .toDate(toDate)
                .deliveryStatus(deliveryStatus)
                .paymentMethod(paymentMethod)
                .codSettlementStatus(codSettlementStatus)
                .build();
        DeliveryPartnerReportResponseDto report = reportService.buildReportForPartnerUser(userId, filter);
        reportService.recordExportAudit(userId, "DELIVERY_PARTNER", "PRINT", report, httpRequest);
        return ResponseEntity.ok(ApiResponse.ok("Report print recorded in audit log", null));
    }

    @GetMapping("/admin/delivery-reports/partner/{partnerProfileId}")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and hasAuthority('PERM_VIEW_DELIVERY_REPORTS')")
    @Operation(summary = "Admin & Super Admin review of a delivery partner's order & COD report")
    public ResponseEntity<ApiResponse<DeliveryPartnerReportResponseDto>> getAdminPartnerReport(
            @PathVariable Long partnerProfileId,
            @RequestParam(defaultValue = "ALL_TIME") DatePreset datePreset,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) DeliveryStatus deliveryStatus,
            @RequestParam(required = false) PaymentMethod paymentMethod,
            @RequestParam(defaultValue = "ALL") CodSettlementFilter codSettlementStatus
    ) {
        ReportFilter filter = ReportFilter.builder()
                .datePreset(datePreset)
                .fromDate(fromDate)
                .toDate(toDate)
                .deliveryStatus(deliveryStatus)
                .paymentMethod(paymentMethod)
                .codSettlementStatus(codSettlementStatus)
                .build();
        return ResponseEntity.ok(ApiResponse.ok(reportService.buildReportForPartnerId(partnerProfileId, filter)));
    }

    @GetMapping("/admin/delivery-reports/partner/{partnerProfileId}/export")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and hasAuthority('PERM_VIEW_DELIVERY_REPORTS')")
    @Operation(summary = "Admin & Super Admin export of a delivery partner's report in PDF, Excel, or CSV")
    public ResponseEntity<byte[]> exportAdminPartnerReport(
            @PathVariable Long partnerProfileId,
            @RequestParam(defaultValue = "PDF") ReportFormat format,
            @RequestParam(defaultValue = "ALL_TIME") DatePreset datePreset,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) DeliveryStatus deliveryStatus,
            @RequestParam(required = false) PaymentMethod paymentMethod,
            @RequestParam(defaultValue = "ALL") CodSettlementFilter codSettlementStatus,
            HttpServletRequest httpRequest
    ) {
        ReportFilter filter = ReportFilter.builder()
                .datePreset(datePreset)
                .fromDate(fromDate)
                .toDate(toDate)
                .deliveryStatus(deliveryStatus)
                .paymentMethod(paymentMethod)
                .codSettlementStatus(codSettlementStatus)
                .build();
        DeliveryPartnerReportResponseDto report = reportService.buildReportForPartnerId(partnerProfileId, filter);
        String actorRole = SecurityUtils.hasRole("SUPER_ADMIN") ? "SUPER_ADMIN" : "ADMIN";
        reportService.recordExportAudit(SecurityUtils.getCurrentUserId(), actorRole, format.name(), report, httpRequest);
        return buildExportResponse(format, report);
    }

    @GetMapping("/admin/delivery-reports/audit-logs")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and hasAuthority('PERM_VIEW_DELIVERY_REPORTS')")
    @Operation(summary = "Audit log of delivery partner report exports and print events")
    public ResponseEntity<ApiResponse<PagedResponse<DeliveryReportAuditLogDto>>> getReportAuditLogs(
            @RequestParam(required = false) Long partnerProfileId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(reportService.getAuditLogs(partnerProfileId, page, size)));
    }

    private ResponseEntity<byte[]> buildExportResponse(ReportFormat format, DeliveryPartnerReportResponseDto report) {
        byte[] bytes;
        String ext;
        String mediaType;
        switch (format) {
            case EXCEL -> {
                bytes = exportService.exportExcel(report);
                ext = "xlsx";
                mediaType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
            }
            case CSV -> {
                bytes = exportService.exportCsv(report);
                ext = "csv";
                mediaType = "text/csv; charset=UTF-8";
            }
            default -> {
                bytes = exportService.exportPdf(report);
                ext = "pdf";
                mediaType = "application/pdf";
            }
        }
        String safeCode = report.getDeliveryPartnerCode() != null
                ? report.getDeliveryPartnerCode().toLowerCase()
                : "partner";
        String filename = "delivery-report-" + safeCode + "-" + report.getReportId().toLowerCase() + "." + ext;
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType(mediaType))
                .body(bytes);
    }
}
