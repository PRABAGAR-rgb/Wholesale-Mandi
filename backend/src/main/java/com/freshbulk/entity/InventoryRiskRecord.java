package com.freshbulk.entity;

import com.freshbulk.enums.InventoryRiskLevel;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "inventory_risk_records")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InventoryRiskRecord extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inventory_batch_id", nullable = false)
    private InventoryBatch inventoryBatch;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(name = "assessment_date", nullable = false)
    private LocalDate assessmentDate;

    @Builder.Default
    @Column(name = "available_qty_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal availableQtyKg = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "days_remaining_to_expiry", nullable = false)
    private int daysRemainingToExpiry = 0;

    @Builder.Default
    @Column(name = "forecast_daily_sales_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal forecastDailySalesKg = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "expected_sellable_qty_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal expectedSellableQtyKg = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "at_risk_qty_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal atRiskQtyKg = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "at_risk_value", nullable = false, precision = 15, scale = 2)
    private BigDecimal atRiskValue = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_level", nullable = false, length = 20)
    private InventoryRiskLevel riskLevel;

    @Column(name = "recommended_action", length = 500)
    private String recommendedAction;
}
