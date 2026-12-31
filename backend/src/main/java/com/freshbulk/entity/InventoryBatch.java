package com.freshbulk.entity;

import com.freshbulk.enums.BatchStatus;
import com.freshbulk.enums.FreshnessLevel;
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
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
        name = "inventory_batches",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_inventory_batches_product_batch",
                columnNames = {"product_id", "batch_number"}
        )
)
public class InventoryBatch extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false, foreignKey = @ForeignKey(name = "fk_inventory_batches_product"))
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "supplier_id", foreignKey = @ForeignKey(name = "fk_inventory_batches_supplier"))
    private SupplierProfile supplier;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "unit_of_measure", nullable = false, length = 20)
    private ProductUnit unitOfMeasure = ProductUnit.KG;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "quality_grade", nullable = false, length = 20)
    private QualityGrade qualityGrade = QualityGrade.GRADE_A;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "freshness_level", nullable = false, length = 20)
    private FreshnessLevel freshnessLevel = FreshnessLevel.FRESH;

    @Size(max = 500)
    @Column(name = "inspection_notes", length = 500)
    private String inspectionNotes;

    @Column(name = "expiry_alert_sent_at")
    private Instant expiryAlertSentAt;

    @Column(name = "expired_processed_at")
    private Instant expiredProcessedAt;

    @NotBlank
    @Size(max = 80)
    @Column(name = "batch_number", nullable = false, length = 80)
    private String batchNumber;

    @NotNull
    @DecimalMin(value = "0.000")
    @Column(name = "received_quantity", nullable = false, precision = 15, scale = 3)
    private BigDecimal receivedQuantity;

    @NotNull
    @DecimalMin(value = "0.000")
    @Column(name = "available_quantity", nullable = false, precision = 15, scale = 3)
    private BigDecimal availableQuantity;

    @NotNull
    @DecimalMin(value = "0.000")
    @Column(name = "reserved_quantity", nullable = false, precision = 15, scale = 3)
    private BigDecimal reservedQuantity = new BigDecimal("0.000");

    @NotNull
    @DecimalMin(value = "0.000")
    @Column(name = "damaged_quantity", nullable = false, precision = 15, scale = 3)
    private BigDecimal damagedQuantity = new BigDecimal("0.000");

    @NotNull
    @DecimalMin(value = "0.00")
    @Column(name = "purchase_price", nullable = false, precision = 15, scale = 2)
    private BigDecimal purchasePrice;

    @Column(name = "purchase_order_id")
    private Long purchaseOrderId;

    @Column(name = "goods_receipt_id")
    private Long goodsReceiptId;

    @NotNull
    @DecimalMin(value = "0.00")
    @Column(name = "allocated_procurement_cost", nullable = false, precision = 15, scale = 2)
    private BigDecimal allocatedProcurementCost = new BigDecimal("0.00");

    @NotNull
    @DecimalMin(value = "0.00")
    @Column(name = "landed_unit_cost", nullable = false, precision = 15, scale = 2)
    private BigDecimal landedUnitCost = new BigDecimal("0.00");

    @Column(name = "harvest_date")
    private LocalDate harvestDate;

    @NotNull
    @Column(name = "received_date", nullable = false)
    private LocalDate receivedDate;

    @Column(name = "expiry_date")
    private LocalDate expiryDate;

    @Size(max = 150)
    @Column(name = "storage_location", length = 150)
    private String storageLocation;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "batch_status", nullable = false, length = 30)
    private BatchStatus batchStatus = BatchStatus.AVAILABLE;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    /**
     * Computes immediately sellable stock: available_quantity - reserved_quantity.
     */
    @Transient
    public BigDecimal getSellableQuantity() {
        BigDecimal available = availableQuantity != null ? availableQuantity : BigDecimal.ZERO;
        BigDecimal reserved = reservedQuantity != null ? reservedQuantity : BigDecimal.ZERO;
        return available.subtract(reserved);
    }

    @PrePersist
    protected void initializeBatchDefaults() {
        if (this.supplier == null && this.product != null) {
            this.supplier = this.product.getSupplier();
        }
        if (this.unitOfMeasure == null) {
            this.unitOfMeasure = this.product != null && this.product.getBaseUnit() != null
                    ? this.product.getBaseUnit() : ProductUnit.KG;
        }
        if (this.qualityGrade == null) {
            this.qualityGrade = this.product != null && this.product.getQualityGrade() != null
                    ? this.product.getQualityGrade() : QualityGrade.GRADE_A;
        }
        if (this.freshnessLevel == null) {
            this.freshnessLevel = FreshnessLevel.FRESH;
        }
        if ((this.landedUnitCost == null || this.landedUnitCost.compareTo(BigDecimal.ZERO) == 0)
                && this.purchasePrice != null) {
            this.landedUnitCost = this.purchasePrice;
        }
    }
}
