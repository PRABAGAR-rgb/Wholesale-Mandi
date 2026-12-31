package com.freshbulk.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "analytics_daily_financials")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AnalyticsDailyFinancials extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "metric_date", nullable = false, unique = true)
    private LocalDate metricDate;

    @Builder.Default
    @Column(name = "gross_revenue", nullable = false, precision = 15, scale = 2)
    private BigDecimal grossRevenue = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "net_revenue", nullable = false, precision = 15, scale = 2)
    private BigDecimal netRevenue = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "cogs_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal cogsAmount = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "gross_profit", nullable = false, precision = 15, scale = 2)
    private BigDecimal grossProfit = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "operating_expenses", nullable = false, precision = 15, scale = 2)
    private BigDecimal operatingExpenses = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "wastage_loss", nullable = false, precision = 15, scale = 2)
    private BigDecimal wastageLoss = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "net_profit", nullable = false, precision = 15, scale = 2)
    private BigDecimal netProfit = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "gst_collected", nullable = false, precision = 15, scale = 2)
    private BigDecimal gstCollected = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "payment_collected_total", nullable = false, precision = 15, scale = 2)
    private BigDecimal paymentCollectedTotal = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "online_collected", nullable = false, precision = 15, scale = 2)
    private BigDecimal onlineCollected = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "cod_collected", nullable = false, precision = 15, scale = 2)
    private BigDecimal codCollected = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "credit_collected", nullable = false, precision = 15, scale = 2)
    private BigDecimal creditCollected = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "refunds_issued", nullable = false, precision = 15, scale = 2)
    private BigDecimal refundsIssued = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "supplier_purchases_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal supplierPurchasesAmount = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "outstanding_receivables", nullable = false, precision = 15, scale = 2)
    private BigDecimal outstandingReceivables = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "outstanding_payables", nullable = false, precision = 15, scale = 2)
    private BigDecimal outstandingPayables = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "computed_at", nullable = false)
    private Instant computedAt = Instant.now();
}
