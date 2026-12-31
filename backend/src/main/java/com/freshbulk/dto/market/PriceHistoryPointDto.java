package com.freshbulk.dto.market;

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
public class PriceHistoryPointDto {

    private Long id;
    private BigDecimal oldPrice;
    private BigDecimal newPrice;
    private Instant effectiveAt;
    private String reason;
    private BigDecimal changeAmount;
    private BigDecimal changePercent;
}
