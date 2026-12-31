package com.freshbulk.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "analytics_daily_sales")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AnalyticsDailySales extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "metric_date", nullable = false, unique = true)
    private LocalDate metricDate;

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
    @Column(name = "returned_orders", nullable = false)
    private int returnedOrders = 0;

    @Builder.Default
    @Column(name = "gross_sales", nullable = false, precision = 15, scale = 2)
    private BigDecimal grossSales = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "discount_total", nullable = false, precision = 15, scale = 2)
    private BigDecimal discountTotal = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "refund_total", nullable = false, precision = 15, scale = 2)
    private BigDecimal refundTotal = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "net_sales", nullable = false, precision = 15, scale = 2)
    private BigDecimal netSales = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "tax_collected", nullable = false, precision = 15, scale = 2)
    private BigDecimal taxCollected = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "average_order_value", nullable = false, precision = 15, scale = 2)
    private BigDecimal averageOrderValue = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "total_normalized_qty_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal totalNormalizedQtyKg = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "active_buying_customers", nullable = false)
    private int activeBuyingCustomers = 0;

    @Builder.Default
    @Column(name = "new_customers", nullable = false)
    private int newCustomers = 0;

    @Builder.Default
    @Column(name = "repeat_customers", nullable = false)
    private int repeatCustomers = 0;

    @Builder.Default
    @Column(name = "cod_orders", nullable = false)
    private int codOrders = 0;

    @Builder.Default
    @Column(name = "online_orders", nullable = false)
    private int onlineOrders = 0;

    @Builder.Default
    @Column(name = "credit_orders", nullable = false)
    private int creditOrders = 0;

    @Builder.Default
    @Column(name = "computed_at", nullable = false)
    private Instant computedAt = Instant.now();
}
