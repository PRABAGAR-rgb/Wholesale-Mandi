package com.freshbulk.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "analytics_delivery_metrics")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AnalyticsDeliveryMetrics extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "delivery_partner_id")
    private DeliveryPartnerProfile deliveryPartner;

    @Column(name = "metric_date", nullable = false)
    private LocalDate metricDate;

    @Builder.Default
    @Column(name = "assigned_count", nullable = false)
    private int assignedCount = 0;

    @Builder.Default
    @Column(name = "delivered_count", nullable = false)
    private int deliveredCount = 0;

    @Builder.Default
    @Column(name = "failed_count", nullable = false)
    private int failedCount = 0;

    @Builder.Default
    @Column(name = "rescheduled_count", nullable = false)
    private int rescheduledCount = 0;

    @Builder.Default
    @Column(name = "on_time_count", nullable = false)
    private int onTimeCount = 0;

    @Builder.Default
    @Column(name = "otp_verified_count", nullable = false)
    private int otpVerifiedCount = 0;

    @Builder.Default
    @Column(name = "pod_uploaded_count", nullable = false)
    private int podUploadedCount = 0;

    @Builder.Default
    @Column(name = "avg_delivery_minutes", nullable = false, precision = 8, scale = 2)
    private BigDecimal avgDeliveryMinutes = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "cod_collected_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal codCollectedAmount = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "cod_settled_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal codSettledAmount = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "cod_pending_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal codPendingAmount = BigDecimal.ZERO;
}
