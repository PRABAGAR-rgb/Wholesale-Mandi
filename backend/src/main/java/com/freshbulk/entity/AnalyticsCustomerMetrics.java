package com.freshbulk.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "analytics_customer_metrics")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AnalyticsCustomerMetrics extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private CustomerProfile customer;

    @Column(name = "snapshot_date", nullable = false)
    private LocalDate snapshotDate;

    @Builder.Default
    @Column(name = "total_orders", nullable = false)
    private int totalOrders = 0;

    @Builder.Default
    @Column(name = "completed_orders", nullable = false)
    private int completedOrders = 0;

    @Builder.Default
    @Column(name = "cancelled_orders", nullable = false)
    private int cancelledOrders = 0;

    @Builder.Default
    @Column(name = "total_spend", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalSpend = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "average_order_value", nullable = false, precision = 15, scale = 2)
    private BigDecimal averageOrderValue = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "total_qty_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal totalQtyKg = BigDecimal.ZERO;

    @Column(name = "last_order_at")
    private Instant lastOrderAt;

    @Column(name = "days_since_last_order")
    private Integer daysSinceLastOrder;

    @Builder.Default
    @Column(name = "credit_limit", nullable = false, precision = 15, scale = 2)
    private BigDecimal creditLimit = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "credit_used", nullable = false, precision = 15, scale = 2)
    private BigDecimal creditUsed = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "overdue_balance", nullable = false, precision = 15, scale = 2)
    private BigDecimal overdueBalance = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "credit_utilization_pct", nullable = false, precision = 6, scale = 2)
    private BigDecimal creditUtilizationPct = BigDecimal.ZERO;
}
