package com.freshbulk.entity;

import com.freshbulk.enums.ReplenishmentStatus;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "replenishment_recommendations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReplenishmentRecommendation extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "recommendation_code", nullable = false, unique = true, length = 64)
    private String recommendationCode;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "preferred_supplier_id")
    private SupplierProfile preferredSupplier;

    @Column(name = "recommendation_date", nullable = false)
    private LocalDate recommendationDate;

    @Builder.Default
    @Column(name = "current_available_qty_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal currentAvailableQtyKg = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "reserved_qty_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal reservedQtyKg = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "incoming_po_qty_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal incomingPoQtyKg = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "expiring_soon_qty_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal expiringSoonQtyKg = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "forecast_daily_demand_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal forecastDailyDemandKg = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "lead_time_days", nullable = false)
    private int leadTimeDays = 2;

    @Builder.Default
    @Column(name = "safety_stock_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal safetyStockKg = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "reorder_point_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal reorderPointKg = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "suggested_order_qty_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal suggestedOrderQtyKg = BigDecimal.ZERO;

    @Column(name = "approved_order_qty_kg", precision = 15, scale = 3)
    private BigDecimal approvedOrderQtyKg;

    @Builder.Default
    @Column(name = "estimated_unit_cost", nullable = false, precision = 12, scale = 2)
    private BigDecimal estimatedUnitCost = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "estimated_total_cost", nullable = false, precision = 15, scale = 2)
    private BigDecimal estimatedTotalCost = BigDecimal.ZERO;

    @Column(name = "urgency_level", nullable = false, length = 20)
    private String urgencyLevel;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private ReplenishmentStatus status = ReplenishmentStatus.PENDING_REVIEW;

    @Column(name = "rationale", length = 1000)
    private String rationale;

    @Column(name = "reviewed_by")
    private Long reviewedBy;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(name = "review_notes", length = 500)
    private String reviewNotes;

    @Column(name = "draft_purchase_order_id")
    private Long draftPurchaseOrderId;

    @Version
    @Builder.Default
    private Long version = 0L;
}
