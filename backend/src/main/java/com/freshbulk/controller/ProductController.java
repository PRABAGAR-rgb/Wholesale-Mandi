package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.pricing.PricePreviewRequest;
import com.freshbulk.dto.pricing.PricePreviewResponse;
import com.freshbulk.dto.product.BulkPricingTierDto;
import com.freshbulk.dto.product.ProductDetailDto;
import com.freshbulk.dto.product.ProductFilterParams;
import com.freshbulk.dto.product.ProductSummaryDto;
import com.freshbulk.enums.ProductUnit;
import com.freshbulk.enums.QualityGrade;
import com.freshbulk.service.PricingManagementService;
import com.freshbulk.service.ProductQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/products")
@RequiredArgsConstructor
@Tag(name = "Products", description = "Public read-only wholesale vegetable catalogue endpoints")
public class ProductController {

    private final ProductQueryService productQueryService;
    private final PricingManagementService pricingManagementService;

    @GetMapping
    @Operation(summary = "Browse and filter publicly available wholesale vegetables")
    public ResponseEntity<ApiResponse<PagedResponse<ProductSummaryDto>>> getProducts(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(name = "q", required = false) String query,
            @RequestParam(name = "category", required = false) String categorySlug,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) QualityGrade grade,
            @RequestParam(required = false) Boolean availableOnly,
            @RequestParam(required = false) Boolean organicOnly,
            @RequestParam(required = false) Long supplierId,
            @RequestParam(required = false) ProductUnit unit,
            @RequestParam(name = "maxMinOrderQty", required = false) BigDecimal maxMinOrderQuantity,
            @RequestParam(required = false) Boolean featuredOnly,
            @RequestParam(defaultValue = "relevance") String sort
    ) {
        ProductFilterParams filters = ProductFilterParams.builder()
                .query(query)
                .categorySlug(categorySlug)
                .minPrice(minPrice)
                .maxPrice(maxPrice)
                .qualityGrade(grade)
                .availableOnly(availableOnly)
                .organicOnly(organicOnly)
                .supplierId(supplierId)
                .unit(unit)
                .maxMinOrderQuantity(maxMinOrderQuantity)
                .featuredOnly(featuredOnly)
                .build();

        PagedResponse<ProductSummaryDto> response = productQueryService.getProducts(filters, page, size, sort);
        return ResponseEntity.ok(ApiResponse.ok("Products retrieved successfully", response));
    }

    @GetMapping("/featured")
    @Operation(summary = "Get featured wholesale vegetables")
    public ResponseEntity<ApiResponse<List<ProductSummaryDto>>> getFeaturedProducts(
            @RequestParam(defaultValue = "8") int limit
    ) {
        List<ProductSummaryDto> products = productQueryService.getFeaturedProducts(limit);
        return ResponseEntity.ok(ApiResponse.ok("Featured products retrieved successfully", products));
    }

    @GetMapping("/{idOrSlug}")
    @Operation(summary = "Get full wholesale vegetable details by numeric ID or slug")
    public ResponseEntity<ApiResponse<ProductDetailDto>> getProductByIdOrSlug(@PathVariable String idOrSlug) {
        ProductDetailDto product = productQueryService.getProductByIdOrSlug(idOrSlug);
        return ResponseEntity.ok(ApiResponse.ok("Product retrieved successfully", product));
    }

    @GetMapping("/slug/{slug}")
    @Operation(summary = "Get full wholesale vegetable details by slug")
    public ResponseEntity<ApiResponse<ProductDetailDto>> getProductBySlugExplicit(@PathVariable String slug) {
        ProductDetailDto product = productQueryService.getProductBySlug(slug);
        return ResponseEntity.ok(ApiResponse.ok("Product retrieved successfully", product));
    }

    @PostMapping("/{id}/price-preview")
    @Operation(summary = "Calculate authoritative backend wholesale price preview for a quantity")
    public ResponseEntity<ApiResponse<PricePreviewResponse>> previewWholesalePrice(
            @PathVariable Long id,
            @Valid @RequestBody PricePreviewRequest request
    ) {
        PricePreviewResponse preview = pricingManagementService.previewWholesalePrice(id, request);
        return ResponseEntity.ok(ApiResponse.ok("Wholesale price preview calculated", preview));
    }

    @GetMapping("/{slug}/related")
    @Operation(summary = "Get related wholesale vegetables from the same category")
    public ResponseEntity<ApiResponse<List<ProductSummaryDto>>> getRelatedProducts(
            @PathVariable String slug,
            @RequestParam(defaultValue = "4") int limit
    ) {
        List<ProductSummaryDto> related = productQueryService.getRelatedProducts(slug, limit);
        return ResponseEntity.ok(ApiResponse.ok("Related products retrieved successfully", related));
    }

    @GetMapping("/{slug}/bulk-pricing")
    @Operation(summary = "Get currently active wholesale bulk pricing tiers for a product")
    public ResponseEntity<ApiResponse<List<BulkPricingTierDto>>> getBulkPricing(@PathVariable String slug) {
        List<BulkPricingTierDto> tiers = productQueryService.getBulkPricingForProduct(slug);
        return ResponseEntity.ok(ApiResponse.ok("Bulk pricing tiers retrieved successfully", tiers));
    }
}
