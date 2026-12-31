package com.freshbulk.dto.pricing;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Data
public class BulkDailyPriceUpdateRequest {

    @Valid
    @NotEmpty(message = "At least one product price update is required")
    private List<PriceItem> items;

    private Instant effectiveAt;

    @Size(max = 255)
    private String reason;

    @Data
    public static class PriceItem {
        @NotNull
        private Long productId;

        @NotNull
        @DecimalMin("0.01")
        private BigDecimal newPrice;

        @DecimalMin("0.01")
        private BigDecimal marketReferencePrice;
    }
}
