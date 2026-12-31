package com.freshbulk.dto.product;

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
public class ProductDetailDto {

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
    private BigDecimal basePrice;
    private BigDecimal taxRate;
    private String hsnCode;
    private BigDecimal minimumOrderQuantity;
    private BigDecimal quantityIncrement;
    private QualityGrade qualityGrade;
    private String originLocation;
    private boolean organic;
    private boolean featured;
    private BigDecimal availableStock;
    private boolean inStock;
    private List<ProductImageDto> images;
    private List<BulkPricingTierDto> bulkPricingTiers;
    private String priceSourceLabel;
    private Instant updatedAt;
}
