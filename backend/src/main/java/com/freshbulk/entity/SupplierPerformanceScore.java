package com.freshbulk.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "supplier_performance_scores")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupplierPerformanceScore extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "supplier_id", nullable = false)
    private SupplierProfile supplier;

    @Column(name = "period_start", nullable = false)
    private LocalDate periodStart;

    @Column(name = "period_end", nullable = false)
    private LocalDate periodEnd;

    @Builder.Default
    @Column(name = "observation_count", nullable = false)
    private int observationCount = 0;

    @Builder.Default
    @Column(name = "quality_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal qualityScore = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "delivery_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal deliveryScore = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "price_competitiveness_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal priceCompetitivenessScore = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "fulfillment_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal fulfillmentScore = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "weighted_overall_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal weightedOverallScore = BigDecimal.ZERO;

    @Column(name = "performance_tier", nullable = false, length = 30)
    private String performanceTier;

    @Builder.Default
    @Column(name = "has_sufficient_observations", nullable = false)
    private boolean hasSufficientObservations = false;

    @Column(name = "computed_at", nullable = false)
    private Instant computedAt;
}
