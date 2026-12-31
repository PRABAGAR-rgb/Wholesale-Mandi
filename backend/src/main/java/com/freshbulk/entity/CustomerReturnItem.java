package com.freshbulk.entity;

import com.freshbulk.enums.ProductUnit;
import com.freshbulk.enums.ReturnItemDisposition;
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
@Table(name = "customer_return_items")
public class CustomerReturnItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_return_id", nullable = false, foreignKey = @ForeignKey(name = "fk_cri_cr"))
    private CustomerReturn customerReturn;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_item_id", nullable = false, foreignKey = @ForeignKey(name = "fk_cri_oi"))
    private OrderItem orderItem;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false, foreignKey = @ForeignKey(name = "fk_cri_product"))
    private Product product;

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
    @Column(name = "unit_price_snapshot", nullable = false, precision = 15, scale = 2)
    private BigDecimal unitPriceSnapshot;

    @NotNull
    @DecimalMin("0.00")
    @Column(name = "line_credit_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal lineCreditAmount = BigDecimal.ZERO;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "disposition", nullable = false, length = 30)
    private ReturnItemDisposition disposition = ReturnItemDisposition.PENDING_INSPECTION;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "restored_batch_id", foreignKey = @ForeignKey(name = "fk_cri_batch"))
    private InventoryBatch restoredBatch;

    @Size(max = 500)
    @Column(name = "inspection_notes", length = 500)
    private String inspectionNotes;
}
