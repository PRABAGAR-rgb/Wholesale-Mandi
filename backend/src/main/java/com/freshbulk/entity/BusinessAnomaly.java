package com.freshbulk.entity;

import com.freshbulk.enums.AnomalySeverity;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "business_anomalies")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BusinessAnomaly extends CreatedAtEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "anomaly_code", nullable = false, unique = true, length = 64)
    private String anomalyCode;

    @Column(name = "anomaly_type", nullable = false, length = 60)
    private String anomalyType;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", nullable = false, length = 20)
    private AnomalySeverity severity;

    @Column(name = "entity_type", length = 50)
    private String entityType;

    @Column(name = "entity_id")
    private Long entityId;

    @Column(name = "metric_name", nullable = false, length = 80)
    private String metricName;

    @Builder.Default
    @Column(name = "expected_value", nullable = false, precision = 15, scale = 2)
    private BigDecimal expectedValue = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "observed_value", nullable = false, precision = 15, scale = 2)
    private BigDecimal observedValue = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "deviation_pct", nullable = false, precision = 8, scale = 2)
    private BigDecimal deviationPct = BigDecimal.ZERO;

    @Column(name = "summary", nullable = false, length = 500)
    private String summary;

    @Column(name = "detected_at", nullable = false)
    private Instant detectedAt;
}
