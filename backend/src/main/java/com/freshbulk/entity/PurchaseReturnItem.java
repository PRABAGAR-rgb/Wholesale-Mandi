package com.freshbulk.entity;

import com.freshbulk.enums.ProductUnit;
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

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "purchase_return_items")
public class PurchaseReturnItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "purchase_return_id", nullable = false, foreignKey = @ForeignKey(name = "fk_pri_pr"))
    private PurchaseReturn purchaseReturn;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "goods_receipt_item_id", nullable = false, foreignKey = @ForeignKey(name = "fk_pri_grni"))
    private GoodsReceiptItem goodsReceiptItem;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false, foreignKey = @ForeignKey(name = "fk_pri_product"))
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "inventory_batch_id", foreignKey = @ForeignKey(name = "fk_pri_batch"))
    private InventoryBatch inventoryBatch;

    @NotNull
    @DecimalMin("0.001")
    @Column(name = "returned_quantity", nullable = false, precision = 15, scale = 3)
    private BigDecimal returnedQuantity;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "unit", nullable = false, length = 20)
    private ProductUnit unit;

    @NotNull
    @DecimalMin("0.00")
    @Column(name = "unit_cost_snapshot", nullable = false, precision = 15, scale = 2)
    private BigDecimal unitCostSnapshot;

    @NotNull
    @DecimalMin("0.00")
    @Column(name = "line_credit_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal lineCreditAmount = BigDecimal.ZERO;

    @Column(name = "previously_accepted", nullable = false)
    private boolean previouslyAccepted = false;

    @Size(max = 500)
    @Column(name = "reason", length = 500)
    private String reason;
}
