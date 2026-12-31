package com.freshbulk.dto.inventory;

import com.freshbulk.enums.ProductStatus;
import com.freshbulk.enums.ProductUnit;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InventorySummaryDto {

    private Long productId;
    private String productName;
    private String sku;
    private String categoryName;
    private Long supplierId;
    private String supplierName;
    private ProductUnit baseUnit;
    private ProductUnit inventoryUnit;
    private BigDecimal unitConversionFactor;
    private BigDecimal basePrice;
    private BigDecimal lowStockThreshold;
    private BigDecimal availableStock;
    private BigDecimal reservedStock;
    private BigDecimal sellableStock;
    private int activeBatchCount;
    private int expiringSoonBatchCount;
    private boolean lowStock;
    private boolean outOfStock;
    private ProductStatus productStatus;
}
