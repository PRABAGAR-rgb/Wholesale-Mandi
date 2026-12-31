package com.freshbulk.dto.product;

import com.freshbulk.enums.ProductStatus;
import com.freshbulk.enums.ProductUnit;
import com.freshbulk.enums.QualityGrade;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductManagementDto {

    private Long id;
    private String name;
    private String slug;
    private String sku;
    private String shortDescription;
    private String description;
    private Long categoryId;
    private String categoryName;
    private String categorySlug;
    private Long supplierId;
    private String supplierName;
    private String farmName;
    private ProductUnit baseUnit;
    private ProductUnit inventoryUnit;
    private BigDecimal unitConversionFactor;
    private BigDecimal basePrice;
    private BigDecimal taxRate;
    private String hsnCode;
    private BigDecimal minimumOrderQuantity;
    private BigDecimal quantityIncrement;
    private BigDecimal lowStockThreshold;
    private QualityGrade qualityGrade;
    private String originLocation;
    private String storageInstructions;
    private String seasonalAvailability;
    private boolean organic;
    private boolean featured;
    private ProductStatus productStatus;
    private String rejectionReason;
    private boolean hasPendingReapproval;
    private BigDecimal availableStock;
    private BigDecimal reservedStock;
    private BigDecimal sellableStock;
    private boolean lowStock;
    private boolean outOfStock;
    private List<ProductImageDto> images;
    private List<BulkPricingTierDto> bulkPricingTiers;
    private List<ProductApprovalHistoryDto> approvals;
    private Instant approvedAt;
    private Instant createdAt;
    private Instant updatedAt;
}
