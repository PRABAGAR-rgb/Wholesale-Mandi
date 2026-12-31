package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.category.CategoryManagementDto;
import com.freshbulk.dto.category.CategorySaveRequest;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.CategoryManagementService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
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

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/categories")
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_MANAGE_CATEGORIES')")
@RequiredArgsConstructor
@Tag(name = "Admin Categories", description = "Wholesale vegetable category administration")
public class AdminCategoryController {

    private final CategoryManagementService categoryManagementService;

    @GetMapping
    @Operation(summary = "List all categories with product counts")
    public ResponseEntity<ApiResponse<List<CategoryManagementDto>>> listAll() {
        return ResponseEntity.ok(ApiResponse.ok(
                "Categories retrieved successfully",
                categoryManagementService.listAllCategories()
        ));
    }

    @PostMapping
    @Operation(summary = "Create a wholesale vegetable category")
    public ResponseEntity<ApiResponse<CategoryManagementDto>> create(
            @Valid @RequestBody CategorySaveRequest requestDto,
            HttpServletRequest request
    ) {
        CategoryManagementDto created = categoryManagementService.createCategory(
                requestDto, SecurityUtils.getCurrentUserId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Category created successfully", created));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a wholesale vegetable category")
    public ResponseEntity<ApiResponse<CategoryManagementDto>> update(
            @PathVariable Long id,
            @Valid @RequestBody CategorySaveRequest requestDto,
            HttpServletRequest request
    ) {
        CategoryManagementDto updated = categoryManagementService.updateCategory(
                id, requestDto, SecurityUtils.getCurrentUserId(), request);
        return ResponseEntity.ok(ApiResponse.ok("Category updated successfully", updated));
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Activate or deactivate a category")
    public ResponseEntity<ApiResponse<CategoryManagementDto>> updateStatus(
            @PathVariable Long id,
            @RequestParam boolean active,
            HttpServletRequest request
    ) {
        CategoryManagementDto updated = categoryManagementService.updateCategoryStatus(
                id, active, SecurityUtils.getCurrentUserId(), request);
        return ResponseEntity.ok(ApiResponse.ok("Category status updated", updated));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Safely delete an unused category")
    public ResponseEntity<ApiResponse<Void>> delete(
            @PathVariable Long id,
            HttpServletRequest request
    ) {
        categoryManagementService.deleteCategorySafely(id, SecurityUtils.getCurrentUserId(), request);
        return ResponseEntity.ok(ApiResponse.ok("Category deleted successfully", null));
    }
}
