package com.freshbulk.entity;

import com.freshbulk.enums.PaymentStatus;
import com.freshbulk.enums.PurchaseStatus;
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
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
        name = "purchase_orders",
        uniqueConstraints = @UniqueConstraint(name = "uk_purchase_orders_number", columnNames = "po_number")
)
public class PurchaseOrder extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Size(max = 50)
    @Column(name = "po_number", nullable = false, length = 50)
    private String poNumber;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "supplier_id", nullable = false, foreignKey = @ForeignKey(name = "fk_purchase_orders_supplier"))
    private SupplierProfile supplier;

    @NotNull
    @Column(name = "purchase_date", nullable = false)
    private LocalDate purchaseDate;

    @Column(name = "expected_delivery_date")
    private LocalDate expectedDeliveryDate;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "purchase_status", nullable = false, length = 30)
    private PurchaseStatus purchaseStatus = PurchaseStatus.DRAFT;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "payment_status", nullable = false, length = 30)
    private PaymentStatus paymentStatus = PaymentStatus.PENDING;

    @NotNull
    @DecimalMin("0.00")
    @Column(name = "subtotal", nullable = false, precision = 15, scale = 2)
    private BigDecimal subtotal = BigDecimal.ZERO;

    @NotNull
    @DecimalMin("0.00")
    @Column(name = "discount_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal discountAmount = BigDecimal.ZERO;

    @NotNull
    @DecimalMin("0.00")
    @Column(name = "transportation_charges", nullable = false, precision = 15, scale = 2)
    private BigDecimal transportationCharges = BigDecimal.ZERO;

    @NotNull
    @DecimalMin("0.00")
    @Column(name = "loading_charges", nullable = false, precision = 15, scale = 2)
    private BigDecimal loadingCharges = BigDecimal.ZERO;

    @NotNull
    @DecimalMin("0.00")
    @Column(name = "unloading_charges", nullable = false, precision = 15, scale = 2)
    private BigDecimal unloadingCharges = BigDecimal.ZERO;

    @NotNull
    @DecimalMin("0.00")
    @Column(name = "other_expenses", nullable = false, precision = 15, scale = 2)
    private BigDecimal otherExpenses = BigDecimal.ZERO;

    @NotNull
    @DecimalMin("0.00")
    @Column(name = "tax_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal taxAmount = BigDecimal.ZERO;

    @NotNull
    @DecimalMin("0.00")
    @Column(name = "grand_total", nullable = false, precision = 15, scale = 2)
    private BigDecimal grandTotal = BigDecimal.ZERO;

    @Size(max = 1000)
    @Column(name = "notes", length = 1000)
    private String notes;

    @Size(max = 500)
    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by", foreignKey = @ForeignKey(name = "fk_purchase_orders_created_by"))
    private User createdBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "submitted_by", foreignKey = @ForeignKey(name = "fk_purchase_orders_submitted_by"))
    private User submittedBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approved_by", foreignKey = @ForeignKey(name = "fk_purchase_orders_approved_by"))
    private User approvedBy;

    @Column(name = "submitted_at")
    private Instant submittedAt;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @OneToMany(mappedBy = "purchaseOrder", fetch = FetchType.LAZY)
    private List<PurchaseOrderItem> items = new ArrayList<>();

    public BigDecimal getTotalProcurementCharges() {
        return transportationCharges
                .add(loadingCharges)
                .add(unloadingCharges)
                .add(otherExpenses);
    }
}
