package com.freshbulk.entity;

import com.freshbulk.enums.FulfillmentStatus;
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
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
        name = "order_fulfillments",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_order_fulfillments_number", columnNames = "fulfillment_number"),
                @UniqueConstraint(name = "uk_order_fulfillments_order_supplier", columnNames = {"order_id", "supplier_id"})
        }
)
public class OrderFulfillment extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false, foreignKey = @ForeignKey(name = "fk_order_fulfillments_order"))
    private Order order;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "supplier_id", nullable = false, foreignKey = @ForeignKey(name = "fk_order_fulfillments_supplier"))
    private SupplierProfile supplier;

    @NotBlank
    @Size(max = 50)
    @Column(name = "fulfillment_number", nullable = false, length = 50)
    private String fulfillmentNumber;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "fulfillment_status", nullable = false, length = 30)
    private FulfillmentStatus fulfillmentStatus = FulfillmentStatus.PLACED;

    @NotNull
    @Column(name = "subtotal", nullable = false, precision = 15, scale = 2)
    private BigDecimal subtotal = new BigDecimal("0.00");

    @NotNull
    @Column(name = "discount_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal discountAmount = new BigDecimal("0.00");

    @NotNull
    @Column(name = "tax_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal taxAmount = new BigDecimal("0.00");

    @Size(max = 500)
    @Column(name = "supplier_notes", length = 500)
    private String supplierNotes;

    @Column(name = "confirmed_at")
    private Instant confirmedAt;

    @Column(name = "packed_at")
    private Instant packedAt;

    @Column(name = "dispatched_at")
    private Instant dispatchedAt;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @OneToMany(mappedBy = "fulfillment", fetch = FetchType.LAZY)
    private List<OrderItem> items = new ArrayList<>();
}
