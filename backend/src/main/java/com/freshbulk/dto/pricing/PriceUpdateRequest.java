package com.freshbulk.dto.pricing;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

@Data
public class PriceUpdateRequest {

    @NotNull(message = "New price is required")
    @DecimalMin(value = "0.01", message = "Price must be positive")
    private BigDecimal newPrice;

    @DecimalMin(value = "0.01", message = "Market reference price must be positive")
    private BigDecimal marketReferencePrice;

    private Instant effectiveAt;

    @Size(max = 255)
    private String reason;
}
