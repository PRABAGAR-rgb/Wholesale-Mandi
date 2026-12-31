package com.freshbulk.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "analytics_daily_inventory")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AnalyticsDailyInventory extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "metric_date", nullable = false, unique = true)
    private LocalDate metricDate;

    @Builder.Default
    @Column(name = "total_skus", nullable = false)
    private int totalSkus = 0;

    @Builder.Default
    @Column(name = "in_stock_skus", nullable = false)
    private int inStockSkus = 0;

    @Builder.Default
    @Column(name = "low_stock_skus", nullable = false)
    private int lowStockSkus = 0;

    @Builder.Default
    @Column(name = "out_of_stock_skus", nullable = false)
    private int outOfStockSkus = 0;

    @Builder.Default
    @Column(name = "expiring_soon_batches", nullable = false)
    private int expiringSoonBatches = 0;

    @Builder.Default
    @Column(name = "expired_batches", nullable = false)
    private int expiredBatches = 0;

    @Builder.Default
    @Column(name = "total_available_qty_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal totalAvailableQtyKg = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "total_reserved_qty_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal totalReservedQtyKg = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "stock_valuation_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal stockValuationAmount = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "daily_wastage_qty_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal dailyWastageQtyKg = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "daily_wastage_cost", nullable = false, precision = 15, scale = 2)
    private BigDecimal dailyWastageCost = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "turnover_ratio", nullable = false, precision = 10, scale = 4)
    private BigDecimal turnoverRatio = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "computed_at", nullable = false)
    private Instant computedAt = Instant.now();
}
