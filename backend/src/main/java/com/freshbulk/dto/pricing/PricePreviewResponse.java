package com.freshbulk.dto.pricing;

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
public class PricePreviewResponse {

    private Long productId;
    private String productName;
    private BigDecimal quantity;
    private ProductUnit unit;
    private BigDecimal basePrice;
    private BigDecimal appliedUnitPrice;
    private BigDecimal totalPrice;
    private BigDecimal savings;
    private boolean available;
    private BigDecimal availableStock;
    private BigDecimal minimumOrderQuantity;
    private BigDecimal quantityIncrement;
    private BigDecimal appliedTierMinimumQuantity;
    private BigDecimal appliedTierMaximumQuantity;
    private String priceSourceLabel;
}
