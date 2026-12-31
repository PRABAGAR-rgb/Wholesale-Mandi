package com.freshbulk.entity;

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
@Table(name = "goods_receipt_items")
public class GoodsReceiptItem extends CreatedAtEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "goods_receipt_id", nullable = false, foreignKey = @ForeignKey(name = "fk_grni_grn"))
    private GoodsReceipt goodsReceipt;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "purchase_order_item_id", nullable = false, foreignKey = @ForeignKey(name = "fk_grni_poi"))
    private PurchaseOrderItem purchaseOrderItem;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false, foreignKey = @ForeignKey(name = "fk_grni_product"))
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "inventory_batch_id", foreignKey = @ForeignKey(name = "fk_grni_batch"))
    private InventoryBatch inventoryBatch;

    @NotNull
    @DecimalMin("0.000")
    @Column(name = "received_quantity", nullable = false, precision = 15, scale = 3)
    private BigDecimal receivedQuantity;

    @NotNull
    @DecimalMin("0.000")
    @Column(name = "accepted_quantity", nullable = false, precision = 15, scale = 3)
    private BigDecimal acceptedQuantity;

    @NotNull
    @DecimalMin("0.000")
    @Column(name = "rejected_quantity", nullable = false, precision = 15, scale = 3)
    private BigDecimal rejectedQuantity = BigDecimal.ZERO;

    @NotNull
    @DecimalMin("0.000")
    @Column(name = "damaged_quantity", nullable = false, precision = 15, scale = 3)
    private BigDecimal damagedQuantity = BigDecimal.ZERO;

    @Column(name = "actual_weight", precision = 15, scale = 3)
    private BigDecimal actualWeight;

    @Enumerated(EnumType.STRING)
    @Column(name = "quality_grade", length = 20)
    private QualityGrade qualityGrade;

    @Size(max = 80)
    @Column(name = "batch_number", length = 80)
    private String batchNumber;

    @Column(name = "harvest_date")
    private LocalDate harvestDate;

    @Column(name = "expiry_date")
    private LocalDate expiryDate;

    @NotNull
    @DecimalMin("0.00")
    @Column(name = "unit_purchase_price", nullable = false, precision = 15, scale = 2)
    private BigDecimal unitPurchasePrice;

    @NotNull
    @DecimalMin("0.00")
    @Column(name = "allocated_cost", nullable = false, precision = 15, scale = 2)
    private BigDecimal allocatedCost = BigDecimal.ZERO;

    @NotNull
    @DecimalMin("0.00")
    @Column(name = "landed_unit_cost", nullable = false, precision = 15, scale = 2)
    private BigDecimal landedUnitCost = BigDecimal.ZERO;

    @NotNull
    @DecimalMin("0.00")
    @Column(name = "line_total_cost", nullable = false, precision = 15, scale = 2)
    private BigDecimal lineTotalCost = BigDecimal.ZERO;

    @Size(max = 500)
    @Column(name = "inspection_notes", length = 500)
    private String inspectionNotes;
}
