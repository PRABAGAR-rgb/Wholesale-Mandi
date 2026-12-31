package com.freshbulk.entity;

import com.freshbulk.enums.ProductUnit;
import com.freshbulk.enums.WastageApprovalStatus;
import com.freshbulk.enums.WastageReason;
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
import java.time.Instant;
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "wastage_records")
public class WastageRecord extends CreatedAtEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false, foreignKey = @ForeignKey(name = "fk_wastage_records_product"))
    private Product product;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inventory_batch_id", nullable = false, foreignKey = @ForeignKey(name = "fk_wastage_records_batch"))
    private InventoryBatch inventoryBatch;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "supplier_id", nullable = false, foreignKey = @ForeignKey(name = "fk_wastage_records_supplier"))
    private SupplierProfile supplier;

    @NotNull
    @DecimalMin(value = "0.001")
    @Column(name = "wasted_quantity", nullable = false, precision = 15, scale = 3)
    private BigDecimal wastedQuantity;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "unit", nullable = false, length = 20)
    private ProductUnit unit;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "reason", nullable = false, length = 30)
    private WastageReason reason;

    @Size(max = 500)
    @Column(name = "description", length = 500)
    private String description;

    @NotNull
    @Column(name = "wastage_date", nullable = false)
    private LocalDate wastageDate;

    @NotNull
    @DecimalMin(value = "0.00")
    @Column(name = "estimated_cost_impact", nullable = false, precision = 15, scale = 2)
    private BigDecimal estimatedCostImpact = BigDecimal.ZERO;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recorded_by", foreignKey = @ForeignKey(name = "fk_wastage_records_user"))
    private User recordedBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "inventory_movement_id", foreignKey = @ForeignKey(name = "fk_wastage_records_movement"))
    private InventoryMovement inventoryMovement;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "approval_status", nullable = false, length = 30)
    private WastageApprovalStatus approvalStatus = WastageApprovalStatus.APPROVED;

    @NotNull
    @DecimalMin(value = "0.00")
    @Column(name = "unit_cost", nullable = false, precision = 15, scale = 2)
    private BigDecimal unitCost = BigDecimal.ZERO;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approved_by", foreignKey = @ForeignKey(name = "fk_wastage_records_approver"))
    private User approvedBy;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @Size(max = 500)
    @Column(name = "approval_notes", length = 500)
    private String approvalNotes;
}
