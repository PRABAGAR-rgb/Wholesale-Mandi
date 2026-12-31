package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.category.CategoryDto;
import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.product.ProductFilterParams;
import com.freshbulk.dto.product.ProductSummaryDto;
import com.freshbulk.repository.CategoryRepository;
import com.freshbulk.service.CategoryQueryService;
import com.freshbulk.service.ProductQueryService;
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
@RequestMapping("/api/v1/categories")
@RequiredArgsConstructor
@Tag(name = "Categories", description = "Public read-only wholesale vegetable category endpoints")
public class CategoryController {

    private final CategoryQueryService categoryQueryService;
    private final CategoryRepository categoryRepository;
    private final ProductQueryService productQueryService;

    @GetMapping
    @Operation(summary = "List active vegetable categories with hierarchy and active product counts")
    public ResponseEntity<ApiResponse<List<CategoryDto>>> getCategories() {
        List<CategoryDto> categories = categoryQueryService.getActiveCategories();
        return ResponseEntity.ok(ApiResponse.ok("Categories retrieved successfully", categories));
    }

    @GetMapping("/{slug}")
    @Operation(summary = "Get active vegetable category details by slug")
    public ResponseEntity<ApiResponse<CategoryDto>> getCategoryBySlug(@PathVariable String slug) {
        CategoryDto category = categoryQueryService.getCategoryBySlug(slug);
        return ResponseEntity.ok(ApiResponse.ok("Category retrieved successfully", category));
    }

    @GetMapping("/{idOrSlug}/products")
    @Operation(summary = "Get publicly active products under a category by ID or slug")
    public ResponseEntity<ApiResponse<PagedResponse<ProductSummaryDto>>> getCategoryProducts(
            @PathVariable String idOrSlug,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "relevance") String sort
    ) {
        String slug = idOrSlug;
        if (idOrSlug != null && idOrSlug.matches("^\\d+$")) {
            slug = categoryRepository.findById(Long.valueOf(idOrSlug))
                    .map(c -> c.getSlug())
                    .orElse(idOrSlug);
        }
        PagedResponse<ProductSummaryDto> products = productQueryService.getProducts(
                ProductFilterParams.builder().categorySlug(slug).build(),
                page,
                size,
                sort
        );
        return ResponseEntity.ok(ApiResponse.ok("Category products retrieved successfully", products));
    }
}
