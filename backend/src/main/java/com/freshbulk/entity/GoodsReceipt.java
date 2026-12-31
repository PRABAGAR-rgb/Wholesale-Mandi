package com.freshbulk.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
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
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
        name = "goods_receipts",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_goods_receipts_number", columnNames = "grn_number"),
                @UniqueConstraint(name = "uk_goods_receipts_idempotency", columnNames = "idempotency_key")
        }
)
public class GoodsReceipt extends CreatedAtEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Size(max = 50)
    @Column(name = "grn_number", nullable = false, length = 50)
    private String grnNumber;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "purchase_order_id", nullable = false, foreignKey = @ForeignKey(name = "fk_grn_po"))
    private PurchaseOrder purchaseOrder;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "supplier_id", nullable = false, foreignKey = @ForeignKey(name = "fk_grn_supplier"))
    private SupplierProfile supplier;

    @Size(max = 100)
    @Column(name = "idempotency_key", length = 100)
    private String idempotencyKey;

    @NotNull
    @Column(name = "received_date", nullable = false)
    private LocalDate receivedDate;

    @NotNull
    @DecimalMin("0.000")
    @Column(name = "total_received_quantity", nullable = false, precision = 15, scale = 3)
    private BigDecimal totalReceivedQuantity = BigDecimal.ZERO;

    @NotNull
    @DecimalMin("0.000")
    @Column(name = "total_accepted_quantity", nullable = false, precision = 15, scale = 3)
    private BigDecimal totalAcceptedQuantity = BigDecimal.ZERO;

    @NotNull
    @DecimalMin("0.000")
    @Column(name = "total_rejected_quantity", nullable = false, precision = 15, scale = 3)
    private BigDecimal totalRejectedQuantity = BigDecimal.ZERO;

    @NotNull
    @DecimalMin("0.000")
    @Column(name = "total_damaged_quantity", nullable = false, precision = 15, scale = 3)
    private BigDecimal totalDamagedQuantity = BigDecimal.ZERO;

    @NotNull
    @DecimalMin("0.00")
    @Column(name = "allocated_procurement_cost", nullable = false, precision = 15, scale = 2)
    private BigDecimal allocatedProcurementCost = BigDecimal.ZERO;

    @NotNull
    @DecimalMin("0.00")
    @Column(name = "accepted_goods_value", nullable = false, precision = 15, scale = 2)
    private BigDecimal acceptedGoodsValue = BigDecimal.ZERO;

    @NotNull
    @DecimalMin("0.00")
    @Column(name = "total_landed_cost", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalLandedCost = BigDecimal.ZERO;

    @Size(max = 1000)
    @Column(name = "inspection_notes", length = 1000)
    private String inspectionNotes;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "received_by", foreignKey = @ForeignKey(name = "fk_grn_receiver"))
    private User receivedBy;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @OneToMany(mappedBy = "goodsReceipt", fetch = FetchType.LAZY)
    private List<GoodsReceiptItem> items = new ArrayList<>();
}
