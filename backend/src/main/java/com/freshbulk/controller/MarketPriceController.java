package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.market.MarketPriceItemDto;
import com.freshbulk.dto.market.PriceHistoryPointDto;
import com.freshbulk.service.MarketPriceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Catalogue Prices", description = "FreshBulk catalogue wholesale price list and recorded price history")
public class MarketPriceController {

    private final MarketPriceService marketPriceService;

    @GetMapping("/prices/today")
    @Operation(summary = "List FreshBulk current catalogue wholesale prices and latest price deltas")
    public ResponseEntity<ApiResponse<List<MarketPriceItemDto>>> getTodayPrices(
            @RequestParam(name = "q", required = false) String query,
            @RequestParam(name = "category", required = false) String categorySlug,
            @RequestParam(defaultValue = "name,asc") String sort
    ) {
        List<MarketPriceItemDto> prices = marketPriceService.getTodayCataloguePrices(query, categorySlug, sort);
        return ResponseEntity.ok(ApiResponse.ok("Catalogue prices retrieved successfully", prices));
    }

    @GetMapping("/products/{slug}/price-history")
    @Operation(summary = "Get recorded historical catalogue price entries for a product")
    public ResponseEntity<ApiResponse<List<PriceHistoryPointDto>>> getProductPriceHistory(
            @PathVariable String slug,
            @RequestParam(required = false) Integer days
    ) {
        List<PriceHistoryPointDto> history = marketPriceService.getProductPriceHistory(slug, days);
        return ResponseEntity.ok(ApiResponse.ok("Price history retrieved successfully", history));
    }
}
