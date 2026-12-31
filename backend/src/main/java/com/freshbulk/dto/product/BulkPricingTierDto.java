package com.freshbulk.dto.product;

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
public class BulkPricingTierDto {

    private Long id;
    private BigDecimal minimumQuantity;
    private BigDecimal maximumQuantity;
    private BigDecimal pricePerUnit;
    private Instant effectiveFrom;
    private Instant effectiveUntil;
    private boolean active;
}
