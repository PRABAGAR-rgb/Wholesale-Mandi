package com.freshbulk.dto.pricing;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

@Data
public class BulkPricingTierRequest {

    @NotNull(message = "Minimum quantity is required")
    @DecimalMin(value = "0.001", message = "Minimum quantity must be positive")
    private BigDecimal minimumQuantity;

    @DecimalMin(value = "0.001", message = "Maximum quantity must be positive")
    private BigDecimal maximumQuantity;

    @NotNull(message = "Price per unit is required")
    @DecimalMin(value = "0.01", message = "Price per unit must be positive")
    private BigDecimal pricePerUnit;

    private Instant effectiveFrom;

    private Instant effectiveUntil;

    private Boolean active = Boolean.TRUE;
}
