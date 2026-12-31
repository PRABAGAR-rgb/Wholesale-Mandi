package com.freshbulk.entity;

import com.freshbulk.enums.CustomerSegmentRfm;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "customer_segments")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CustomerSegment extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false, unique = true)
    private CustomerProfile customer;

    @Enumerated(EnumType.STRING)
    @Column(name = "segment_code", nullable = false, length = 40)
    private CustomerSegmentRfm segmentCode;

    @Builder.Default
    @Column(name = "recency_days", nullable = false)
    private int recencyDays = 0;

    @Builder.Default
    @Column(name = "frequency_orders", nullable = false)
    private int frequencyOrders = 0;

    @Builder.Default
    @Column(name = "monetary_spend", nullable = false, precision = 15, scale = 2)
    private BigDecimal monetarySpend = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "recency_score", nullable = false)
    private int recencyScore = 1;

    @Builder.Default
    @Column(name = "frequency_score", nullable = false)
    private int frequencyScore = 1;

    @Builder.Default
    @Column(name = "monetary_score", nullable = false)
    private int monetaryScore = 1;

    @Builder.Default
    @Column(name = "rfm_composite_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal rfmCompositeScore = BigDecimal.ZERO;

    @Column(name = "computed_at", nullable = false)
    private Instant computedAt;
}
