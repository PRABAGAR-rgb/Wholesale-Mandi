package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.admin.SupplierApplicationDto;
import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.product.ProductApprovalDecisionRequest;
import com.freshbulk.dto.product.ProductImageDto;
import com.freshbulk.dto.product.ProductImageReorderRequest;
import com.freshbulk.dto.product.ProductManagementDto;
import com.freshbulk.dto.product.ProductSaveRequest;
import com.freshbulk.dto.product.ProductStatusUpdateRequest;
import com.freshbulk.dto.report.CatalogAuditLogDto;
import com.freshbulk.enums.ProductStatus;
import com.freshbulk.enums.VerificationStatus;
import com.freshbulk.mapper.DtoMapper;
import com.freshbulk.repository.CatalogAuditLogRepository;
import com.freshbulk.repository.SupplierProfileRepository;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.ProductImageService;
import com.freshbulk.service.ProductManagementService;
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
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
@Tag(name = "Admin Products", description = "Administrative product management, approval workflow, media, and audit logs")
public class AdminProductController {

    private final ProductManagementService productManagementService;
    private final ProductImageService productImageService;
    private final SupplierProfileRepository supplierProfileRepository;
    private final CatalogAuditLogRepository catalogAuditLogRepository;

    @GetMapping("/products")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and (hasAuthority('PERM_MANAGE_PRODUCTS') or hasAuthority('PERM_APPROVE_PRODUCTS'))")
    @Operation(summary = "List and filter all wholesale products")
    public ResponseEntity<ApiResponse<PagedResponse<ProductManagementDto>>> listProducts(
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Long supplierId,
            @RequestParam(required = false) ProductStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.desc("id")));
        return ResponseEntity.ok(ApiResponse.ok(
                "Products retrieved",
                productManagementService.listProducts(supplierId, categoryId, status, search, pageable)
        ));
    }

    @GetMapping("/products/suppliers")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_MANAGE_PRODUCTS')")
    @Operation(summary = "List approved suppliers for product and inventory forms")
    public ResponseEntity<ApiResponse<List<SupplierApplicationDto>>> listApprovedSuppliers() {
        List<SupplierApplicationDto> suppliers = supplierProfileRepository
                .findByVerificationStatus(VerificationStatus.APPROVED, PageRequest.of(0, 200))
                .getContent()
                .stream()
                .map(DtoMapper::toSupplierApplicationDto)
                .toList();
        return ResponseEntity.ok(ApiResponse.ok("Approved suppliers retrieved", suppliers));
    }

    @PostMapping("/products")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_MANAGE_PRODUCTS')")
    @Operation(summary = "Create a wholesale vegetable product")
    public ResponseEntity<ApiResponse<ProductManagementDto>> createProduct(
            @Valid @RequestBody ProductSaveRequest requestDto,
            HttpServletRequest request
    ) {
        ProductManagementDto created = productManagementService.createProduct(
                requestDto, SecurityUtils.getCurrentUserId(), true, null, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Product created successfully", created));
    }

    @GetMapping("/products/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and (hasAuthority('PERM_MANAGE_PRODUCTS') or hasAuthority('PERM_APPROVE_PRODUCTS'))")
    @Operation(summary = "Get product management details by ID")
    public ResponseEntity<ApiResponse<ProductManagementDto>> getProduct(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Product retrieved",
                productManagementService.getProduct(id, null)
        ));
    }

    @PutMapping("/products/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_MANAGE_PRODUCTS')")
    @Operation(summary = "Update product details")
    public ResponseEntity<ApiResponse<ProductManagementDto>> updateProduct(
            @PathVariable Long id,
            @Valid @RequestBody ProductSaveRequest requestDto,
            HttpServletRequest request
    ) {
        ProductManagementDto updated = productManagementService.updateProduct(
                id, requestDto, SecurityUtils.getCurrentUserId(), true, null, request);
        return ResponseEntity.ok(ApiResponse.ok("Product updated successfully", updated));
    }

    @PatchMapping("/products/{id}/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_MANAGE_PRODUCTS')")
    @Operation(summary = "Activate, deactivate, or archive a product")
    public ResponseEntity<ApiResponse<ProductManagementDto>> updateProductStatus(
            @PathVariable Long id,
            @Valid @RequestBody ProductStatusUpdateRequest statusReq,
            HttpServletRequest request
    ) {
        ProductManagementDto updated = productManagementService.updateProductStatus(
                id, statusReq.getStatus(), statusReq.getReason(), SecurityUtils.getCurrentUserId(), true, null, request);
        return ResponseEntity.ok(ApiResponse.ok("Product status updated", updated));
    }

    @PostMapping("/products/{id}/approve")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_APPROVE_PRODUCTS')")
    @Operation(summary = "Approve a pending product or pending product reapproval")
    public ResponseEntity<ApiResponse<ProductManagementDto>> approveProduct(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) ProductApprovalDecisionRequest decision,
            HttpServletRequest request
    ) {
        ProductManagementDto approved = productManagementService.approveProduct(
                id, decision, SecurityUtils.getCurrentUserId(), request);
        return ResponseEntity.ok(ApiResponse.ok("Product approved", approved));
    }

    @PostMapping("/products/{id}/reject")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_APPROVE_PRODUCTS')")
    @Operation(summary = "Reject a product with mandatory feedback reason")
    public ResponseEntity<ApiResponse<ProductManagementDto>> rejectProduct(
            @PathVariable Long id,
            @Valid @RequestBody ProductApprovalDecisionRequest decision,
            HttpServletRequest request
    ) {
        ProductManagementDto rejected = productManagementService.rejectProduct(
                id, decision, SecurityUtils.getCurrentUserId(), request);
        return ResponseEntity.ok(ApiResponse.ok("Product rejected", rejected));
    }

    @PostMapping(value = "/products/{id}/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_MANAGE_PRODUCTS')")
    @Operation(summary = "Upload a validated JPG, PNG, or WEBP product image")
    public ResponseEntity<ApiResponse<ProductImageDto>> uploadImage(
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) String altText,
            @RequestParam(defaultValue = "false") boolean primary,
            HttpServletRequest request
    ) {
        ProductImageDto dto = productImageService.uploadImage(
                id, file, altText, primary, SecurityUtils.getCurrentUserId(), null, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Product image uploaded", dto));
    }

    @PatchMapping("/products/{id}/images/order")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_MANAGE_PRODUCTS')")
    @Operation(summary = "Reorder product images and set primary image")
    public ResponseEntity<ApiResponse<List<ProductImageDto>>> reorderImages(
            @PathVariable Long id,
            @RequestBody ProductImageReorderRequest req
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Product images updated",
                productImageService.reorderAndSetPrimary(id, req, SecurityUtils.getCurrentUserId(), null)
        ));
    }

    @DeleteMapping("/products/{id}/images/{imageId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_MANAGE_PRODUCTS')")
    @Operation(summary = "Delete a product image")
    public ResponseEntity<ApiResponse<Void>> deleteImage(
            @PathVariable Long id,
            @PathVariable Long imageId,
            HttpServletRequest request
    ) {
        productImageService.deleteImage(id, imageId, SecurityUtils.getCurrentUserId(), null, request);
        return ResponseEntity.ok(ApiResponse.ok("Product image deleted", null));
    }

    @GetMapping("/catalog-audit-logs")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_VIEW_PLATFORM_REPORTS')")
    @Operation(summary = "List catalog and inventory audit log records")
    public ResponseEntity<ApiResponse<Page<CatalogAuditLogDto>>> listCatalogAuditLogs(
            @RequestParam(required = false) String resourceType,
            @RequestParam(required = false) Long resourceId,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        Page<CatalogAuditLogDto> page = catalogAuditLogRepository.searchLogs(resourceType, resourceId, pageable)
                .map(l -> CatalogAuditLogDto.builder()
                        .id(l.getId())
                        .actorName(l.getActorUser() != null ? l.getActorUser().getFullName() : "System")
                        .actorEmail(l.getActorUser() != null ? l.getActorUser().getEmail() : null)
                        .actionType(l.getActionType())
                        .resourceType(l.getResourceType())
                        .resourceId(l.getResourceId())
                        .beforeValues(l.getBeforeValues())
                        .afterValues(l.getAfterValues())
                        .reason(l.getReason())
                        .createdAt(l.getCreatedAt())
                        .build());
        return ResponseEntity.ok(ApiResponse.ok("Catalog audit logs retrieved", page));
    }
}
