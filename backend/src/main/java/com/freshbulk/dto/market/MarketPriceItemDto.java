package com.freshbulk.dto.market;

import com.freshbulk.enums.ProductUnit;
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
public class MarketPriceItemDto {

    private Long productId;
    private String productName;
    private String slug;
    private String sku;
    private Long categoryId;
    private String categoryName;
    private String categorySlug;
    private String supplierName;
    private ProductUnit unit;
    private BigDecimal currentPrice;
    private BigDecimal previousPrice;
    private BigDecimal priceChange;
    private BigDecimal priceChangePercent;
    private String trend;
    private Instant lastUpdatedAt;
    private String priceSourceLabel;
    private boolean demonstrationData;
}
