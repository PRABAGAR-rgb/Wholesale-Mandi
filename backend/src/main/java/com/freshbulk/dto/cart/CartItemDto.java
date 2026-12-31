package com.freshbulk.dto.cart;

import com.freshbulk.enums.ProductUnit;
import com.freshbulk.enums.QualityGrade;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CartItemDto {
    private Long id;
    private Long productId;
    private String productName;
    private String slug;
    private String sku;
    private String categoryName;
    private String categorySlug;
    private Long supplierId;
    private String supplierName;
    private String primaryImageUrl;
    private ProductUnit sellingUnit;
    private QualityGrade qualityGrade;
    private BigDecimal quantity;
    private BigDecimal minimumOrderQuantity;
    private BigDecimal quantityIncrement;
    private BigDecimal baseUnitPrice;
    private BigDecimal applicableUnitPrice;
    private BigDecimal appliedTierMinimumQuantity;
    private BigDecimal appliedTierMaximumQuantity;
    private BigDecimal lineBaseAmount;
    private BigDecimal lineDiscountAmount;
    private BigDecimal lineSubtotal;
    private BigDecimal taxRate;
    private BigDecimal lineTaxAmount;
    private BigDecimal lineTotalWithTax;
    private BigDecimal availableStock;
    private boolean available;
    private String availabilityStatus;
    private String availabilityMessage;
}
