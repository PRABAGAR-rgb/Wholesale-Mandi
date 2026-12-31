package com.freshbulk.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "analytics_supplier_metrics")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AnalyticsSupplierMetrics extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "supplier_id", nullable = false)
    private SupplierProfile supplier;

    @Column(name = "snapshot_date", nullable = false)
    private LocalDate snapshotDate;

    @Builder.Default
    @Column(name = "total_purchase_orders", nullable = false)
    private int totalPurchaseOrders = 0;

    @Builder.Default
    @Column(name = "received_orders", nullable = false)
    private int receivedOrders = 0;

    @Builder.Default
    @Column(name = "on_time_deliveries", nullable = false)
    private int onTimeDeliveries = 0;

    @Builder.Default
    @Column(name = "total_purchased_qty_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal totalPurchasedQtyKg = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "accepted_qty_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal acceptedQtyKg = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "rejected_qty_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal rejectedQtyKg = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "total_purchase_spend", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalPurchaseSpend = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "wastage_cost", nullable = false, precision = 15, scale = 2)
    private BigDecimal wastageCost = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "average_lead_time_days", nullable = false, precision = 6, scale = 2)
    private BigDecimal averageLeadTimeDays = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "computed_at", nullable = false)
    private Instant computedAt = Instant.now();
}
