package com.freshbulk.service;

import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.inventory.StockReceiveRequest;
import com.freshbulk.dto.pricing.BulkPricingTierRequest;
import com.freshbulk.dto.product.BulkPricingTierDto;
import com.freshbulk.dto.product.ProductApprovalDecisionRequest;
import com.freshbulk.dto.product.ProductApprovalHistoryDto;
import com.freshbulk.dto.product.ProductImageDto;
import com.freshbulk.dto.product.ProductManagementDto;
import com.freshbulk.dto.product.ProductSaveRequest;
import com.freshbulk.entity.Category;
import com.freshbulk.entity.InventoryBatch;
import com.freshbulk.entity.Product;
import com.freshbulk.entity.ProductApproval;
import com.freshbulk.entity.ProductImage;
import com.freshbulk.entity.SupplierProfile;
import com.freshbulk.entity.User;
import com.freshbulk.entity.UserRole;
import com.freshbulk.enums.AccountStatus;
import com.freshbulk.enums.BatchStatus;
import com.freshbulk.enums.NotificationType;
import com.freshbulk.enums.ProductApprovalAction;
import com.freshbulk.enums.ProductStatus;
import com.freshbulk.enums.ProductUnit;
import com.freshbulk.enums.QualityGrade;
import com.freshbulk.enums.RoleName;
import com.freshbulk.enums.VerificationStatus;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.ForbiddenActionException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.mapper.ProductMapper;
import com.freshbulk.repository.BulkPricingRepository;
import com.freshbulk.repository.CategoryRepository;
import com.freshbulk.repository.InventoryBatchRepository;
import com.freshbulk.repository.ProductApprovalRepository;
import com.freshbulk.repository.ProductImageRepository;
import com.freshbulk.repository.ProductRepository;
import com.freshbulk.repository.SupplierProfileRepository;
import com.freshbulk.repository.UserRepository;
import com.freshbulk.repository.UserRoleRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Complete Admin and Supplier wholesale product lifecycle service with approval workflows,
 * sensitive-edit reapproval snapshot protection, SKU generation, and ownership enforcement.
 */
@Service
@RequiredArgsConstructor
public class ProductManagementService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final SupplierProfileRepository supplierProfileRepository;
    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final ProductImageRepository productImageRepository;
    private final BulkPricingRepository bulkPricingRepository;
    private final InventoryBatchRepository inventoryBatchRepository;
    private final ProductApprovalRepository approvalRepository;
    private final SkuGeneratorService skuGeneratorService;
    private final PricingManagementService pricingManagementService;
    private final InventoryManagementService inventoryManagementService;
    private final ProductMapper productMapper;
    private final CatalogAuditService catalogAuditService;
    private final NotificationService notificationService;
    private final EmailNotificationService emailNotificationService;
    private final JsonMapper jsonMapper;

    @Transactional(readOnly = true)
    public PagedResponse<ProductManagementDto> listProducts(
            Long supplierId,
            Long categoryId,
            ProductStatus status,
            String search,
            Pageable pageable
    ) {
        String cleanSearch = StringUtils.hasText(search) ? search.trim() : null;
        Page<Product> page = productRepository.filterManagementProducts(
                categoryId, supplierId, status, cleanSearch, pageable);
        List<ProductManagementDto> content = page.getContent().stream()
                .map(this::toManagementDto)
                .toList();
        return PagedResponse.fromPage(new PageImpl<>(content, pageable, page.getTotalElements()));
    }

    @Transactional(readOnly = true)
    public ProductManagementDto getProduct(Long productId, Long requiredSupplierId) {
        Product product = findAccessibleProduct(productId, requiredSupplierId);
        return toManagementDto(product);
    }

    @Transactional
    public ProductManagementDto createProduct(
            ProductSaveRequest req,
            Long actorUserId,
            boolean isAdminActor,
            Long supplierProfileIdFromSession,
            HttpServletRequest httpRequest
    ) {
        User actor = userRepository.findById(actorUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        SupplierProfile supplier = resolveTargetSupplier(req.getSupplierId(), isAdminActor, supplierProfileIdFromSession);
        Category category = categoryRepository.findById(req.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + req.getCategoryId()));
        if (!category.isActive()) {
            throw new BadRequestException("Cannot assign product to an inactive category");
        }

        validateProductQuantities(req);

        Product product = new Product();
        product.setSupplier(supplier);
        product.setCategory(category);
        product.setName(req.getName().trim());
        product.setSlug(resolveUniqueSlug(req.getName(), null));
        product.setSku(skuGeneratorService.generateUniqueSku(req.getName()));
        product.setCreatedBy(actor);
        product.setUpdatedBy(actor);
        applyNonIdentityFields(product, req, isAdminActor);

        ProductStatus initialStatus;
        if (isAdminActor && Boolean.TRUE.equals(req.getPublishImmediately())) {
            initialStatus = ProductStatus.ACTIVE;
            product.setApprovedBy(actor);
            product.setApprovedAt(Instant.now());
        } else if (Boolean.TRUE.equals(req.getSubmitForApproval())) {
            initialStatus = ProductStatus.PENDING_APPROVAL;
        } else {
            initialStatus = ProductStatus.DRAFT;
        }
        product.setProductStatus(initialStatus);

        Product saved = productRepository.save(product);

        if (req.getBulkPricingTiers() != null && !req.getBulkPricingTiers().isEmpty()) {
            List<BulkPricingTierRequest> tierReqs = req.getBulkPricingTiers().stream().map(t -> {
                BulkPricingTierRequest r = new BulkPricingTierRequest();
                r.setMinimumQuantity(t.getMinimumQuantity());
                r.setMaximumQuantity(t.getMaximumQuantity());
                r.setPricePerUnit(t.getPricePerUnit());
                r.setEffectiveFrom(t.getEffectiveFrom());
                r.setEffectiveUntil(t.getEffectiveUntil());
                r.setActive(t.getActive());
                return r;
            }).toList();
            pricingManagementService.replaceBulkPricingTiers(
                    saved.getId(),
                    tierReqs,
                    actorUserId,
                    isAdminActor ? null : supplier.getId(),
                    httpRequest
            );
        }

        if (req.getOpeningStock() != null && req.getOpeningStock().getQuantity() != null) {
            StockReceiveRequest stockReq = new StockReceiveRequest();
            stockReq.setProductId(saved.getId());
            stockReq.setQuantity(req.getOpeningStock().getQuantity());
            stockReq.setPurchaseCostPerUnit(req.getOpeningStock().getPurchaseCostPerUnit());
            stockReq.setBatchNumber(req.getOpeningStock().getBatchNumber());
            stockReq.setHarvestDate(req.getOpeningStock().getHarvestDate());
            stockReq.setReceivedDate(req.getOpeningStock().getReceivedDate());
            stockReq.setExpiryDate(req.getOpeningStock().getExpiryDate());
            stockReq.setFreshnessLevel(req.getOpeningStock().getFreshnessLevel());
            stockReq.setStorageLocation(req.getOpeningStock().getStorageLocation());
            stockReq.setInspectionNotes(req.getOpeningStock().getInspectionNotes());
            stockReq.setOpeningStock(true);
            inventoryManagementService.receiveStock(
                    stockReq,
                    actorUserId,
                    isAdminActor ? null : supplier.getId(),
                    httpRequest
            );
        }

        if (initialStatus == ProductStatus.PENDING_APPROVAL) {
            recordApprovalEvent(saved, ProductApprovalAction.SUBMITTED, ProductStatus.DRAFT, ProductStatus.PENDING_APPROVAL, actor, "Submitted on creation");
            notifyAdminsOfSubmission(saved);
        } else if (initialStatus == ProductStatus.ACTIVE) {
            recordApprovalEvent(saved, ProductApprovalAction.APPROVED, ProductStatus.DRAFT, ProductStatus.ACTIVE, actor, "Published by administrator");
        }

        catalogAuditService.record(
                actorUserId,
                "PRODUCT_CREATED",
                "PRODUCT",
                saved.getId(),
                null,
                Map.of("sku", saved.getSku(), "name", saved.getName(), "status", saved.getProductStatus().name(), "basePrice", saved.getBasePrice()),
                "Product created",
                httpRequest
        );

        return toManagementDto(saved);
    }

    @Transactional
    public ProductManagementDto updateProduct(
            Long productId,
            ProductSaveRequest req,
            Long actorUserId,
            boolean isAdminActor,
            Long requiredSupplierId,
            HttpServletRequest httpRequest
    ) {
        Product product = findAccessibleProduct(productId, requiredSupplierId);
        if (product.getProductStatus() == ProductStatus.ARCHIVED) {
            throw new BadRequestException("Archived products cannot be edited");
        }

        Category category = categoryRepository.findById(req.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + req.getCategoryId()));
        validateProductQuantities(req);

        User actor = userRepository.findById(actorUserId).orElse(null);
        Map<String, Object> before = Map.of(
                "name", product.getName(),
                "categoryId", product.getCategory().getId(),
                "basePrice", product.getBasePrice(),
                "baseUnit", product.getBaseUnit().name(),
                "qualityGrade", product.getQualityGrade().name(),
                "status", product.getProductStatus().name()
        );

        boolean currentlyLive = product.getProductStatus() == ProductStatus.ACTIVE
                || product.getProductStatus() == ProductStatus.APPROVED;

        if (!isAdminActor && currentlyLive && hasSensitiveProductChanges(product, req)) {
            // Preserve live approved catalogue data until Admin approves sensitive changes
            Map<String, Object> pending = new LinkedHashMap<>();
            pending.put("name", req.getName().trim());
            pending.put("categoryId", req.getCategoryId());
            pending.put("baseUnit", req.getBaseUnit().name());
            pending.put("qualityGrade", req.getQualityGrade().name());
            pending.put("minimumOrderQuantity", req.getMinimumOrderQuantity());
            pending.put("quantityIncrement", req.getQuantityIncrement());
            pending.put("basePrice", req.getBasePrice().setScale(2, RoundingMode.HALF_UP));
            product.setHasPendingReapproval(true);
            product.setPendingChangesJson(jsonMapper.writeValueAsString(pending));

            // Non-sensitive descriptive updates can apply safely
            product.setShortDescription(trimOrNull(req.getShortDescription()));
            product.setDescription(trimOrNull(req.getDescription()));
            product.setStorageInstructions(trimOrNull(req.getStorageInstructions()));
            product.setSeasonalAvailability(trimOrNull(req.getSeasonalAvailability()));
            product.setOriginLocation(trimOrNull(req.getOriginLocation()));
            if (req.getLowStockThreshold() != null) {
                product.setLowStockThreshold(req.getLowStockThreshold().setScale(3, RoundingMode.HALF_UP));
            }
            product.setUpdatedBy(actor);
            Product saved = productRepository.save(product);

            recordApprovalEvent(
                    saved,
                    ProductApprovalAction.REAPPROVAL_REQUIRED,
                    saved.getProductStatus(),
                    saved.getProductStatus(),
                    actor,
                    "Sensitive product attributes modified; awaiting administrator review while approved listing remains live"
            );
            notifyAdminsOfSubmission(saved);
            catalogAuditService.record(
                    actorUserId,
                    "PRODUCT_REAPPROVAL_REQUESTED",
                    "PRODUCT",
                    saved.getId(),
                    before,
                    pending,
                    "Supplier edited sensitive product fields",
                    httpRequest
            );
            return toManagementDto(saved);
        }

        if (isAdminActor && req.getSupplierId() != null && !req.getSupplierId().equals(product.getSupplier().getId())) {
            SupplierProfile newSupplier = supplierProfileRepository.findById(req.getSupplierId())
                    .orElseThrow(() -> new ResourceNotFoundException("Supplier not found: " + req.getSupplierId()));
            product.setSupplier(newSupplier);
        }

        product.setCategory(category);
        product.setName(req.getName().trim());
        applyNonIdentityFields(product, req, isAdminActor);
        product.setUpdatedBy(actor);

        if (product.getProductStatus() == ProductStatus.REJECTED && Boolean.TRUE.equals(req.getSubmitForApproval())) {
            product.setProductStatus(ProductStatus.PENDING_APPROVAL);
            product.setRejectionReason(null);
            recordApprovalEvent(product, ProductApprovalAction.SUBMITTED, ProductStatus.REJECTED, ProductStatus.PENDING_APPROVAL, actor, "Resubmitted after revision");
            notifyAdminsOfSubmission(product);
        }

        Product saved = productRepository.save(product);

        if (req.getBulkPricingTiers() != null) {
            List<BulkPricingTierRequest> tierReqs = req.getBulkPricingTiers().stream().map(t -> {
                BulkPricingTierRequest r = new BulkPricingTierRequest();
                r.setMinimumQuantity(t.getMinimumQuantity());
                r.setMaximumQuantity(t.getMaximumQuantity());
                r.setPricePerUnit(t.getPricePerUnit());
                r.setEffectiveFrom(t.getEffectiveFrom());
                r.setEffectiveUntil(t.getEffectiveUntil());
                r.setActive(t.getActive());
                return r;
            }).toList();
            pricingManagementService.replaceBulkPricingTiers(
                    saved.getId(),
                    tierReqs,
                    actorUserId,
                    isAdminActor ? null : saved.getSupplier().getId(),
                    httpRequest
            );
        }

        catalogAuditService.record(
                actorUserId,
                "PRODUCT_UPDATED",
                "PRODUCT",
                saved.getId(),
                before,
                Map.of("name", saved.getName(), "basePrice", saved.getBasePrice(), "status", saved.getProductStatus().name()),
                "Product updated",
                httpRequest
        );
        return toManagementDto(saved);
    }

    @Transactional
    public ProductManagementDto submitForApproval(Long productId, Long supplierProfileId, Long actorUserId, HttpServletRequest httpRequest) {
        Product product = findAccessibleProduct(productId, supplierProfileId);
        if (product.getProductStatus() != ProductStatus.DRAFT && product.getProductStatus() != ProductStatus.REJECTED) {
            throw new BadRequestException("Only DRAFT or REJECTED products can be submitted for approval");
        }
        User actor = userRepository.findById(actorUserId).orElse(null);
        ProductStatus prev = product.getProductStatus();
        product.setProductStatus(ProductStatus.PENDING_APPROVAL);
        product.setRejectionReason(null);
        product.setUpdatedBy(actor);
        Product saved = productRepository.save(product);

        recordApprovalEvent(saved, ProductApprovalAction.SUBMITTED, prev, ProductStatus.PENDING_APPROVAL, actor, "Submitted for administrator review");
        notifyAdminsOfSubmission(saved);

        catalogAuditService.record(
                actorUserId,
                "PRODUCT_SUBMITTED",
                "PRODUCT",
                saved.getId(),
                Map.of("status", prev.name()),
                Map.of("status", ProductStatus.PENDING_APPROVAL.name()),
                "Submitted for approval",
                httpRequest
        );
        return toManagementDto(saved);
    }

    @Transactional
    public ProductManagementDto approveProduct(
            Long productId,
            ProductApprovalDecisionRequest decision,
            Long adminUserId,
            HttpServletRequest httpRequest
    ) {
        Product product = productRepository.findByIdWithDetails(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));

        if (product.getSupplier().getUser() != null
                && product.getSupplier().getUser().getId().equals(adminUserId)) {
            throw new ForbiddenActionException("Suppliers cannot approve their own products");
        }

        User reviewer = userRepository.findById(adminUserId).orElse(null);
        ProductStatus previousStatus = product.getProductStatus();

        if (product.isHasPendingReapproval() && StringUtils.hasText(product.getPendingChangesJson())) {
            applyPendingSnapshot(product, reviewer);
        }

        boolean activate = decision == null || decision.getActivateOnApproval() == null || decision.getActivateOnApproval();
        ProductStatus targetStatus = activate ? ProductStatus.ACTIVE : ProductStatus.APPROVED;
        String comments = decision != null && StringUtils.hasText(decision.getReason())
                ? decision.getReason().trim() : "Approved by marketplace administrator";

        product.setProductStatus(targetStatus);
        product.setRejectionReason(null);
        product.setApprovedBy(reviewer);
        product.setApprovedAt(Instant.now());
        product.setUpdatedBy(reviewer);
        product.setHasPendingReapproval(false);
        product.setPendingChangesJson(null);
        Product saved = productRepository.save(product);

        recordApprovalEvent(saved, ProductApprovalAction.APPROVED, previousStatus, targetStatus, reviewer, comments);

        User supplierUser = saved.getSupplier().getUser();
        if (supplierUser != null) {
            notificationService.notifyUser(
                    supplierUser,
                    "Product Approved: " + saved.getName(),
                    "Your vegetable listing '" + saved.getName() + "' (" + saved.getSku() + ") has been approved.",
                    NotificationType.PRODUCT_APPROVAL,
                    "PRODUCT",
                    saved.getId()
            );
            emailNotificationService.queueProductApproved(
                    supplierUser, saved.getId(), saved.getName(), saved.getSku(), comments);
        }

        catalogAuditService.record(
                adminUserId,
                "PRODUCT_APPROVED",
                "PRODUCT",
                saved.getId(),
                Map.of("status", previousStatus.name()),
                Map.of("status", targetStatus.name()),
                comments,
                httpRequest
        );
        return toManagementDto(saved);
    }

    @Transactional
    public ProductManagementDto rejectProduct(
            Long productId,
            ProductApprovalDecisionRequest decision,
            Long adminUserId,
            HttpServletRequest httpRequest
    ) {
        String reason = decision != null ? decision.getReason() : null;
        if (!StringUtils.hasText(reason)) {
            throw new BadRequestException("A rejection reason is required");
        }
        Product product = productRepository.findByIdWithDetails(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
        User reviewer = userRepository.findById(adminUserId).orElse(null);
        ProductStatus prev = product.getProductStatus();

        if (product.isHasPendingReapproval() && (prev == ProductStatus.ACTIVE || prev == ProductStatus.APPROVED)) {
            product.setHasPendingReapproval(false);
            product.setPendingChangesJson(null);
            product.setRejectionReason(reason.trim());
        } else {
            product.setProductStatus(ProductStatus.REJECTED);
            product.setRejectionReason(reason.trim());
        }
        product.setUpdatedBy(reviewer);
        Product saved = productRepository.save(product);

        recordApprovalEvent(saved, ProductApprovalAction.REJECTED, prev, saved.getProductStatus(), reviewer, reason.trim());

        User supplierUser = saved.getSupplier().getUser();
        if (supplierUser != null) {
            notificationService.notifyUser(
                    supplierUser,
                    "Product Requires Revision: " + saved.getName(),
                    "Your listing '" + saved.getName() + "' was returned for updates: " + reason.trim(),
                    NotificationType.PRODUCT_APPROVAL,
                    "PRODUCT",
                    saved.getId()
            );
            emailNotificationService.queueProductRejected(
                    supplierUser, saved.getId(), saved.getName(), saved.getSku(), reason.trim());
        }

        catalogAuditService.record(
                adminUserId,
                "PRODUCT_REJECTED",
                "PRODUCT",
                saved.getId(),
                Map.of("status", prev.name()),
                Map.of("status", saved.getProductStatus().name(), "reason", reason.trim()),
                reason.trim(),
                httpRequest
        );
        return toManagementDto(saved);
    }

    @Transactional
    public ProductManagementDto updateProductStatus(
            Long productId,
            ProductStatus newStatus,
            String reason,
            Long actorUserId,
            boolean isAdminActor,
            Long requiredSupplierId,
            HttpServletRequest httpRequest
    ) {
        Product product = findAccessibleProduct(productId, requiredSupplierId);
        if (!isAdminActor) {
            if (newStatus == ProductStatus.APPROVED) {
                throw new ForbiddenActionException("Suppliers cannot approve products");
            }
            if (newStatus == ProductStatus.ACTIVE && product.getApprovedAt() == null) {
                throw new ForbiddenActionException("Product must be approved by an administrator before activation");
            }
        }
        if (newStatus == ProductStatus.PENDING_APPROVAL) {
            throw new BadRequestException("Use the submit-for-approval endpoint to submit a product");
        }

        ProductStatus prev = product.getProductStatus();
        User actor = userRepository.findById(actorUserId).orElse(null);
        product.setProductStatus(newStatus);
        product.setUpdatedBy(actor);
        Product saved = productRepository.save(product);

        catalogAuditService.record(
                actorUserId,
                newStatus == ProductStatus.ARCHIVED ? "PRODUCT_ARCHIVED" : "PRODUCT_STATUS_UPDATED",
                "PRODUCT",
                saved.getId(),
                Map.of("status", prev.name()),
                Map.of("status", newStatus.name()),
                StringUtils.hasText(reason) ? reason.trim() : "Status changed to " + newStatus.name(),
                httpRequest
        );
        return toManagementDto(saved);
    }

    @SuppressWarnings("unchecked")
    private void applyPendingSnapshot(Product product, User reviewer) {
        try {
            Map<String, Object> map = jsonMapper.readValue(product.getPendingChangesJson(), Map.class);
            if (map.get("name") instanceof String name) {
                product.setName(name);
            }
            if (map.get("categoryId") instanceof Number catId) {
                categoryRepository.findById(catId.longValue()).ifPresent(product::setCategory);
            }
            if (map.get("baseUnit") instanceof String unitStr) {
                product.setBaseUnit(ProductUnit.valueOf(unitStr));
            }
            if (map.get("qualityGrade") instanceof String gradeStr) {
                product.setQualityGrade(QualityGrade.valueOf(gradeStr));
            }
            if (map.get("minimumOrderQuantity") != null) {
                product.setMinimumOrderQuantity(new BigDecimal(String.valueOf(map.get("minimumOrderQuantity"))).setScale(3, RoundingMode.HALF_UP));
            }
            if (map.get("quantityIncrement") != null) {
                product.setQuantityIncrement(new BigDecimal(String.valueOf(map.get("quantityIncrement"))).setScale(3, RoundingMode.HALF_UP));
            }
            if (map.get("basePrice") != null) {
                product.setBasePrice(new BigDecimal(String.valueOf(map.get("basePrice"))).setScale(2, RoundingMode.HALF_UP));
            }
        } catch (Exception ex) {
            throw new BadRequestException("Unable to parse pending reapproval changes: " + ex.getMessage());
        }
    }

    private boolean hasSensitiveProductChanges(Product existing, ProductSaveRequest req) {
        return !existing.getName().trim().equalsIgnoreCase(req.getName().trim())
                || !existing.getCategory().getId().equals(req.getCategoryId())
                || existing.getBaseUnit() != req.getBaseUnit()
                || existing.getQualityGrade() != req.getQualityGrade()
                || existing.getMinimumOrderQuantity().compareTo(req.getMinimumOrderQuantity()) != 0
                || existing.getBasePrice().compareTo(req.getBasePrice()) != 0;
    }

    private SupplierProfile resolveTargetSupplier(Long requestedSupplierId, boolean isAdminActor, Long sessionSupplierId) {
        if (!isAdminActor) {
            if (sessionSupplierId == null) {
                throw new ForbiddenActionException("Approved supplier profile is required");
            }
            return supplierProfileRepository.findById(sessionSupplierId)
                    .orElseThrow(() -> new ResourceNotFoundException("Supplier profile not found"));
        }
        if (requestedSupplierId == null) {
            throw new BadRequestException("Supplier ID is required when creating a product as administrator");
        }
        SupplierProfile supplier = supplierProfileRepository.findById(requestedSupplierId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found: " + requestedSupplierId));
        if (supplier.getVerificationStatus() != VerificationStatus.APPROVED) {
            throw new BadRequestException("Selected supplier is not approved");
        }
        return supplier;
    }

    private void validateProductQuantities(ProductSaveRequest req) {
        if (req.getQuantityIncrement().compareTo(req.getMinimumOrderQuantity()) > 0) {
            throw new BadRequestException("Quantity increment cannot exceed minimum order quantity");
        }
        if (req.getBasePrice().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Base price must be positive");
        }
    }

    private void applyNonIdentityFields(Product product, ProductSaveRequest req, boolean isAdminActor) {
        product.setShortDescription(trimOrNull(req.getShortDescription()));
        product.setDescription(trimOrNull(req.getDescription()));
        product.setBaseUnit(req.getBaseUnit());
        product.setInventoryUnit(req.getInventoryUnit() != null ? req.getInventoryUnit() : req.getBaseUnit());
        product.setUnitConversionFactor(req.getUnitConversionFactor() != null
                ? req.getUnitConversionFactor().setScale(3, RoundingMode.HALF_UP) : new BigDecimal("1.000"));
        product.setBasePrice(req.getBasePrice().setScale(2, RoundingMode.HALF_UP));
        product.setTaxRate(req.getTaxRate() != null
                ? req.getTaxRate().setScale(2, RoundingMode.HALF_UP) : new BigDecimal("0.00"));
        product.setHsnCode(trimOrNull(req.getHsnCode()));
        product.setMinimumOrderQuantity(req.getMinimumOrderQuantity().setScale(3, RoundingMode.HALF_UP));
        product.setQuantityIncrement(req.getQuantityIncrement().setScale(3, RoundingMode.HALF_UP));
        product.setLowStockThreshold(req.getLowStockThreshold() != null
                ? req.getLowStockThreshold().setScale(3, RoundingMode.HALF_UP)
                : (product.getLowStockThreshold() != null ? product.getLowStockThreshold() : new BigDecimal("10.000")));
        product.setQualityGrade(req.getQualityGrade());
        product.setOriginLocation(trimOrNull(req.getOriginLocation()));
        product.setStorageInstructions(trimOrNull(req.getStorageInstructions()));
        product.setSeasonalAvailability(trimOrNull(req.getSeasonalAvailability()));
        product.setOrganic(Boolean.TRUE.equals(req.getOrganic()));
        if (isAdminActor && req.getFeatured() != null) {
            product.setFeatured(req.getFeatured());
        }
    }

    private String resolveUniqueSlug(String name, Long excludeId) {
        String base = name.trim().toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
        if (!StringUtils.hasText(base)) {
            base = "vegetable";
        }
        String candidate = base;
        int suffix = 1;
        while (true) {
            var existing = productRepository.findBySlug(candidate);
            if (existing.isEmpty() || (excludeId != null && existing.get().getId().equals(excludeId))) {
                return candidate;
            }
            candidate = base + "-" + suffix++;
        }
    }

    private void recordApprovalEvent(
            Product product,
            ProductApprovalAction action,
            ProductStatus prev,
            ProductStatus next,
            User reviewer,
            String comments
    ) {
        ProductApproval approval = new ProductApproval();
        approval.setProduct(product);
        approval.setAction(action);
        approval.setPreviousStatus(prev);
        approval.setNewStatus(next);
        approval.setReviewedBy(reviewer);
        approval.setComments(comments);
        approvalRepository.save(approval);
    }

    private void notifyAdminsOfSubmission(Product product) {
        for (RoleName roleName : Set.of(RoleName.ADMIN, RoleName.SUPER_ADMIN)) {
            Page<UserRole> roles = userRoleRepository.findByRoleNameWithUser(roleName, Pageable.unpaged());
            for (UserRole ur : roles) {
                User admin = ur.getUser();
                if (admin.getAccountStatus() == AccountStatus.ACTIVE) {
                    notificationService.notifyUser(
                            admin,
                            "Product Approval Required: " + product.getName(),
                            product.getSupplier().getSupplierName() + " submitted '" + product.getName() + "' (" + product.getSku() + ").",
                            NotificationType.PRODUCT_APPROVAL,
                            "PRODUCT",
                            product.getId()
                    );
                    emailNotificationService.queueProductSubmittedToAdmin(
                            admin,
                            product.getId(),
                            product.getName(),
                            product.getSku(),
                            product.getSupplier().getSupplierName(),
                            "₹" + product.getBasePrice() + " / " + product.getBaseUnit().name()
                    );
                }
            }
        }
    }

    public Product findAccessibleProduct(Long productId, Long requiredSupplierId) {
        Product product = productRepository.findByIdWithDetails(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
        if (requiredSupplierId != null && !product.getSupplier().getId().equals(requiredSupplierId)) {
            throw new ForbiddenActionException("You can only access or modify your own products");
        }
        return product;
    }

    public ProductManagementDto toManagementDto(Product p) {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        List<InventoryBatch> batches = inventoryBatchRepository.findByProductIdOrderByExpiryDateAscReceivedDateAsc(p.getId());
        BigDecimal available = BigDecimal.ZERO;
        BigDecimal reserved = BigDecimal.ZERO;
        for (InventoryBatch b : batches) {
            if ((b.getBatchStatus() == BatchStatus.AVAILABLE || b.getBatchStatus() == BatchStatus.LOW_STOCK)
                    && (b.getExpiryDate() == null || !b.getExpiryDate().isBefore(today))) {
                available = available.add(b.getAvailableQuantity());
                reserved = reserved.add(b.getReservedQuantity());
            }
        }
        BigDecimal sellable = available.subtract(reserved).max(BigDecimal.ZERO).setScale(3, RoundingMode.HALF_UP);
        BigDecimal threshold = p.getLowStockThreshold() != null ? p.getLowStockThreshold() : new BigDecimal("10.000");
        boolean outOfStock = sellable.compareTo(BigDecimal.ZERO) <= 0;
        boolean lowStock = !outOfStock && sellable.compareTo(threshold) <= 0;

        List<ProductImageDto> images = productImageRepository.findByProductIdOrderByDisplayOrderAsc(p.getId())
                .stream().map(productMapper::toImageDto).toList();
        List<BulkPricingTierDto> tiers = bulkPricingRepository.findByProductIdOrderByMinimumQuantityAsc(p.getId())
                .stream().map(productMapper::toBulkPricingTierDto).toList();
        List<ProductApprovalHistoryDto> approvals = approvalRepository.findByProductIdOrderByCreatedAtDesc(p.getId())
                .stream().map(this::toApprovalDto).toList();

        return ProductManagementDto.builder()
                .id(p.getId())
                .name(p.getName())
                .slug(p.getSlug())
                .sku(p.getSku())
                .shortDescription(p.getShortDescription())
                .description(p.getDescription())
                .categoryId(p.getCategory().getId())
                .categoryName(p.getCategory().getName())
                .categorySlug(p.getCategory().getSlug())
                .supplierId(p.getSupplier().getId())
                .supplierName(p.getSupplier().getSupplierName())
                .farmName(p.getSupplier().getFarmName())
                .baseUnit(p.getBaseUnit())
                .inventoryUnit(p.getInventoryUnit())
                .unitConversionFactor(p.getUnitConversionFactor())
                .basePrice(p.getBasePrice())
                .taxRate(p.getTaxRate())
                .hsnCode(p.getHsnCode())
                .minimumOrderQuantity(p.getMinimumOrderQuantity())
                .quantityIncrement(p.getQuantityIncrement())
                .lowStockThreshold(threshold)
                .qualityGrade(p.getQualityGrade())
                .originLocation(p.getOriginLocation())
                .storageInstructions(p.getStorageInstructions())
                .seasonalAvailability(p.getSeasonalAvailability())
                .organic(p.isOrganic())
                .featured(p.isFeatured())
                .productStatus(p.getProductStatus())
                .rejectionReason(p.getRejectionReason())
                .hasPendingReapproval(p.isHasPendingReapproval())
                .availableStock(available.setScale(3, RoundingMode.HALF_UP))
                .reservedStock(reserved.setScale(3, RoundingMode.HALF_UP))
                .sellableStock(sellable)
                .lowStock(lowStock)
                .outOfStock(outOfStock)
                .images(images)
                .bulkPricingTiers(tiers)
                .approvals(approvals)
                .approvedAt(p.getApprovedAt())
                .createdAt(p.getCreatedAt())
                .updatedAt(p.getUpdatedAt())
                .build();
    }

    private ProductApprovalHistoryDto toApprovalDto(ProductApproval a) {
        return ProductApprovalHistoryDto.builder()
                .id(a.getId())
                .action(a.getAction())
                .previousStatus(a.getPreviousStatus())
                .newStatus(a.getNewStatus())
                .reviewedByName(a.getReviewedBy() != null ? a.getReviewedBy().getFullName() : "System")
                .comments(a.getComments())
                .createdAt(a.getCreatedAt())
                .build();
    }

    private String trimOrNull(String val) {
        return StringUtils.hasText(val) ? val.trim() : null;
    }
}
