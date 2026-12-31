package com.freshbulk.analytics.controller;

import com.freshbulk.analytics.dto.AnalyticsDtos;
import com.freshbulk.analytics.service.*;
import com.freshbulk.dto.ApiResponse;
import com.freshbulk.entity.AnalyticsJobHistory;
import com.freshbulk.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/analytics")
@PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
@RequiredArgsConstructor
public class AdminAnalyticsController {

    private final ExecutiveDashboardService executiveDashboardService;
    private final SalesAnalyticsService salesAnalyticsService;
    private final ProductAnalyticsService productAnalyticsService;
    private final InventoryAnalyticsService inventoryAnalyticsService;
    private final WastageAnalyticsService wastageAnalyticsService;
    private final CustomerAnalyticsService customerAnalyticsService;
    private final SupplierAnalyticsService supplierAnalyticsService;
    private final FinancialAnalyticsService financialAnalyticsService;
    private final PaymentAnalyticsService paymentAnalyticsService;
    private final DeliveryAnalyticsService deliveryAnalyticsService;
    private final AnalyticsAggregationScheduler aggregationScheduler;

    @GetMapping("/overview")
    @PreAuthorize("hasAuthority('PERM_VIEW_BUSINESS_ANALYTICS') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<AnalyticsDtos.ExecutiveDashboardDto>> overview(
            @RequestParam(defaultValue = "30D") String period,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate
    ) {
        return ResponseEntity.ok(ApiResponse.ok(executiveDashboardService.getExecutiveDashboard(period, fromDate, toDate)));
    }

    @GetMapping("/sales")
    @PreAuthorize("hasAuthority('PERM_VIEW_SALES_ANALYTICS') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<AnalyticsDtos.SalesAnalyticsDto>> sales(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate
    ) {
        return ResponseEntity.ok(ApiResponse.ok(salesAnalyticsService.getSalesAnalytics(fromDate, toDate)));
    }

    @GetMapping("/products")
    @PreAuthorize("hasAuthority('PERM_VIEW_SALES_ANALYTICS') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<AnalyticsDtos.ProductAnalyticsDto>> products(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate
    ) {
        return ResponseEntity.ok(ApiResponse.ok(productAnalyticsService.getProductAnalytics(fromDate, toDate)));
    }

    @GetMapping("/inventory")
    @PreAuthorize("hasAuthority('PERM_VIEW_INVENTORY_ANALYTICS') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<AnalyticsDtos.InventoryAnalyticsDto>> inventory() {
        return ResponseEntity.ok(ApiResponse.ok(inventoryAnalyticsService.getInventoryAnalytics()));
    }

    @GetMapping("/wastage")
    @PreAuthorize("hasAuthority('PERM_VIEW_INVENTORY_ANALYTICS') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<AnalyticsDtos.WastageAnalyticsDto>> wastage(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate
    ) {
        return ResponseEntity.ok(ApiResponse.ok(wastageAnalyticsService.getWastageAnalytics(fromDate, toDate)));
    }

    @GetMapping("/customers")
    @PreAuthorize("hasAuthority('PERM_VIEW_CUSTOMER_ANALYTICS') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<AnalyticsDtos.CustomerAnalyticsDto>> customers(
            @RequestParam(defaultValue = "false") boolean refreshSegments
    ) {
        return ResponseEntity.ok(ApiResponse.ok(customerAnalyticsService.getCustomerAnalytics(refreshSegments)));
    }

    @GetMapping("/suppliers")
    @PreAuthorize("hasAuthority('PERM_VIEW_SUPPLIER_ANALYTICS') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<AnalyticsDtos.SupplierAnalyticsDto>> suppliers(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(defaultValue = "false") boolean persistScores
    ) {
        return ResponseEntity.ok(ApiResponse.ok(supplierAnalyticsService.getSupplierAnalytics(fromDate, toDate, persistScores)));
    }

    @GetMapping("/financials")
    @PreAuthorize("hasAuthority('PERM_VIEW_FINANCIAL_ANALYTICS') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<AnalyticsDtos.FinancialAnalyticsDto>> financials(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate
    ) {
        return ResponseEntity.ok(ApiResponse.ok(financialAnalyticsService.getFinancialAnalytics(fromDate, toDate)));
    }

    @GetMapping("/payments")
    @PreAuthorize("hasAuthority('PERM_VIEW_PAYMENT_ANALYTICS') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<AnalyticsDtos.PaymentAnalyticsDto>> payments(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate
    ) {
        return ResponseEntity.ok(ApiResponse.ok(paymentAnalyticsService.getPaymentAnalytics(fromDate, toDate)));
    }

    @GetMapping("/deliveries")
    @PreAuthorize("hasAuthority('PERM_VIEW_DELIVERY_ANALYTICS') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<AnalyticsDtos.DeliveryAnalyticsDto>> deliveries(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate
    ) {
        return ResponseEntity.ok(ApiResponse.ok(deliveryAnalyticsService.getDeliveryAnalytics(fromDate, toDate)));
    }

    @GetMapping("/jobs")
    @PreAuthorize("hasAuthority('PERM_VIEW_ANALYTICS_JOBS') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<AnalyticsJobHistory>>> jobs() {
        return ResponseEntity.ok(ApiResponse.ok(aggregationScheduler.getRecentJobs()));
    }

    @PostMapping("/jobs/aggregate")
    @PreAuthorize("hasAuthority('PERM_VIEW_ANALYTICS_JOBS') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<AnalyticsJobHistory>> triggerAggregation() {
        Long userId = SecurityUtils.getCurrentUserId();
        return ResponseEntity.ok(ApiResponse.ok("Analytics aggregation completed", aggregationScheduler.runDailyAggregation(userId)));
    }
}
