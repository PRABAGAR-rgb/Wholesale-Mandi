package com.freshbulk.entity;

import com.freshbulk.enums.ProductUnit;
import com.freshbulk.enums.QualityGrade;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "purchase_order_items")
public class PurchaseOrderItem extends CreatedAtEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "purchase_order_id", nullable = false, foreignKey = @ForeignKey(name = "fk_poi_po"))
    private PurchaseOrder purchaseOrder;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false, foreignKey = @ForeignKey(name = "fk_poi_product"))
    private Product product;

    @NotBlank
    @Size(max = 180)
    @Column(name = "product_name_snapshot", nullable = false, length = 180)
    private String productNameSnapshot;

    @NotNull
    @DecimalMin("0.001")
    @Column(name = "ordered_quantity", nullable = false, precision = 15, scale = 3)
    private BigDecimal orderedQuantity;

    @NotNull
    @DecimalMin("0.000")
    @Column(name = "received_quantity", nullable = false, precision = 15, scale = 3)
    private BigDecimal receivedQuantity = BigDecimal.ZERO;

    @NotNull
    @DecimalMin("0.000")
    @Column(name = "accepted_quantity", nullable = false, precision = 15, scale = 3)
    private BigDecimal acceptedQuantity = BigDecimal.ZERO;

    @NotNull
    @DecimalMin("0.000")
    @Column(name = "rejected_quantity", nullable = false, precision = 15, scale = 3)
    private BigDecimal rejectedQuantity = BigDecimal.ZERO;

    @NotNull
    @DecimalMin("0.000")
    @Column(name = "damaged_quantity", nullable = false, precision = 15, scale = 3)
    private BigDecimal damagedQuantity = BigDecimal.ZERO;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "purchasing_unit", nullable = false, length = 20)
    private ProductUnit purchasingUnit;

    @NotNull
    @DecimalMin("0.00")
    @Column(name = "unit_purchase_price", nullable = false, precision = 15, scale = 2)
    private BigDecimal unitPurchasePrice;

    @Enumerated(EnumType.STRING)
    @Column(name = "quality_grade", length = 20)
    private QualityGrade qualityGrade;

    @NotNull
    @DecimalMin("0.00")
    @Column(name = "tax_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal taxAmount = BigDecimal.ZERO;

    @NotNull
    @DecimalMin("0.00")
    @Column(name = "line_total", nullable = false, precision = 15, scale = 2)
    private BigDecimal lineTotal;

    @Column(name = "expected_arrival_date")
    private LocalDate expectedArrivalDate;

    public BigDecimal getRemainingReceivableQuantity() {
        return orderedQuantity.subtract(receivedQuantity).max(BigDecimal.ZERO);
    }
}
