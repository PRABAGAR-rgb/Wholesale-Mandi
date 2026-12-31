package com.freshbulk.dto.wishlist;

import com.freshbulk.enums.ProductUnit;
import com.freshbulk.enums.QualityGrade;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WishlistItemDto {

    private Long id;
    private Long productId;
    private String productName;
    private String slug;
    private String sku;
    private String categoryName;
    private String categorySlug;
    private String supplierName;
    private ProductUnit baseUnit;
    private BigDecimal basePrice;
    private BigDecimal minimumOrderQuantity;
    private QualityGrade qualityGrade;
    private boolean organic;
    private BigDecimal availableStock;
    private boolean inStock;
    private String primaryImageUrl;
    private Instant addedAt;
}
