package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.market.MarketPriceItemDto;
import com.freshbulk.dto.market.PriceHistoryPointDto;
import com.freshbulk.dto.pricing.BulkDailyPriceUpdateRequest;
import com.freshbulk.dto.pricing.BulkPricingTierRequest;
import com.freshbulk.dto.pricing.PriceUpdateRequest;
import com.freshbulk.dto.product.BulkPricingTierDto;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.MarketPriceService;
import com.freshbulk.service.PricingManagementService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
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

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
@Tag(name = "Admin Pricing", description = "Daily Arun Wholesale Mandi price updates and bulk quantity tier management")
public class PriceController {

    private final PricingManagementService pricingManagementService;
    private final MarketPriceService marketPriceService;

    @GetMapping("/prices/today")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_UPDATE_PRICES')")
    @Operation(summary = "List current Arun Wholesale Mandi daily prices and deltas")
    public ResponseEntity<ApiResponse<List<MarketPriceItemDto>>> getTodayPrices(
            @RequestParam(name = "q", required = false) String query,
            @RequestParam(name = "category", required = false) String categorySlug,
            @RequestParam(defaultValue = "name,asc") String sort
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Today's Arun Wholesale Mandi prices retrieved",
                marketPriceService.getTodayCataloguePrices(query, categorySlug, sort)
        ));
    }

    @PostMapping("/prices/bulk")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_UPDATE_PRICES')")
    @Operation(summary = "Bulk update daily wholesale selling prices transactionally")
    public ResponseEntity<ApiResponse<List<MarketPriceItemDto>>> bulkUpdatePrices(
            @Valid @RequestBody BulkDailyPriceUpdateRequest req,
            HttpServletRequest request
    ) {
        List<MarketPriceItemDto> updated = pricingManagementService.bulkUpdateDailyPrices(
                req, SecurityUtils.getCurrentUserId(), null, request);
        return ResponseEntity.ok(ApiResponse.ok("Bulk daily prices updated", updated));
    }

    @PostMapping("/products/{id}/prices")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_UPDATE_PRICES')")
    @Operation(summary = "Update wholesale price for a product")
    public ResponseEntity<ApiResponse<MarketPriceItemDto>> updateProductPrice(
            @PathVariable Long id,
            @Valid @RequestBody PriceUpdateRequest req,
            HttpServletRequest request
    ) {
        MarketPriceItemDto updated = pricingManagementService.updateProductPrice(
                id, req, SecurityUtils.getCurrentUserId(), null, request);
        return ResponseEntity.ok(ApiResponse.ok("Product price updated", updated));
    }

    @GetMapping("/products/{id}/price-history")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_UPDATE_PRICES')")
    @Operation(summary = "Get product price history")
    public ResponseEntity<ApiResponse<Page<PriceHistoryPointDto>>> getPriceHistory(
            @PathVariable Long id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant toDate,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Price history retrieved",
                pricingManagementService.getPriceHistory(id, fromDate, toDate, null, pageable)
        ));
    }

    @GetMapping("/products/{id}/bulk-pricing")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_MANAGE_BULK_PRICING')")
    @Operation(summary = "Get all configured bulk pricing tiers for a product")
    public ResponseEntity<ApiResponse<List<BulkPricingTierDto>>> getBulkTiers(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Bulk pricing tiers retrieved",
                pricingManagementService.getBulkPricingTiers(id, null)
        ));
    }

    @PutMapping("/products/{id}/bulk-pricing")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_MANAGE_BULK_PRICING')")
    @Operation(summary = "Validate and replace bulk pricing tiers for a product")
    public ResponseEntity<ApiResponse<List<BulkPricingTierDto>>> replaceBulkTiers(
            @PathVariable Long id,
            @Valid @RequestBody List<BulkPricingTierRequest> tiers,
            HttpServletRequest request
    ) {
        List<BulkPricingTierDto> saved = pricingManagementService.replaceBulkPricingTiers(
                id, tiers, SecurityUtils.getCurrentUserId(), null, request);
        return ResponseEntity.ok(ApiResponse.ok("Bulk pricing tiers saved", saved));
    }
}
