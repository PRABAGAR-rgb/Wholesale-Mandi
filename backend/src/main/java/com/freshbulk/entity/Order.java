package com.freshbulk.entity;

import com.freshbulk.enums.CancellationReason;
import com.freshbulk.enums.DeliveryMethod;
import com.freshbulk.enums.OrderPriority;
import com.freshbulk.enums.OrderStatus;
import com.freshbulk.enums.PaymentMethod;
import com.freshbulk.enums.PaymentStatus;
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
        name = "orders",
        uniqueConstraints = @UniqueConstraint(name = "uk_orders_order_number", columnNames = "order_number")
)
public class Order extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Size(max = 40)
    @Column(name = "order_number", nullable = false, length = 40)
    private String orderNumber;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false, foreignKey = @ForeignKey(name = "fk_orders_customer"))
    private User customer;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "order_status", nullable = false, length = 30)
    private OrderStatus orderStatus = OrderStatus.PLACED;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "payment_status", nullable = false, length = 30)
    private PaymentStatus paymentStatus = PaymentStatus.PENDING;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false, length = 30)
    private PaymentMethod paymentMethod = PaymentMethod.CASH_ON_DELIVERY;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "delivery_method", nullable = false, length = 30)
    private DeliveryMethod deliveryMethod = DeliveryMethod.STANDARD;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "delivery_zone_id", foreignKey = @ForeignKey(name = "fk_orders_delivery_zone"))
    private DeliveryZone deliveryZone;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "delivery_slot_id", foreignKey = @ForeignKey(name = "fk_orders_delivery_slot"))
    private DeliverySlot deliverySlot;

    @Size(max = 120)
    @Column(name = "scheduled_slot_label", length = 120)
    private String scheduledSlotLabel;

    @Size(max = 500)
    @Column(name = "delivery_instructions", length = 500)
    private String deliveryInstructions;

    @NotNull
    @DecimalMin(value = "0.00")
    @Column(name = "base_subtotal", nullable = false, precision = 15, scale = 2)
    private BigDecimal baseSubtotal = new BigDecimal("0.00");

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "quote_id", foreignKey = @ForeignKey(name = "fk_orders_quote"))
    private CheckoutQuote quote;

    @Enumerated(EnumType.STRING)
    @Column(name = "cancellation_reason", length = 50)
    private CancellationReason cancellationReason;

    @Size(max = 500)
    @Column(name = "cancellation_remarks", length = 500)
    private String cancellationRemarks;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cancelled_by", foreignKey = @ForeignKey(name = "fk_orders_cancelled_by"))
    private User cancelledBy;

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

    @Column(name = "expired_at")
    private Instant expiredAt;

    @OneToMany(mappedBy = "order", fetch = FetchType.LAZY)
    private List<OrderFulfillment> fulfillments = new ArrayList<>();

    @NotNull
    @DecimalMin(value = "0.00")
    @Column(name = "subtotal", nullable = false, precision = 15, scale = 2)
    private BigDecimal subtotal;

    @NotNull
    @DecimalMin(value = "0.00")
    @Column(name = "discount_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal discountAmount = new BigDecimal("0.00");

    @NotNull
    @DecimalMin(value = "0.00")
    @Column(name = "tax_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal taxAmount = new BigDecimal("0.00");

    @NotNull
    @DecimalMin(value = "0.00")
    @Column(name = "delivery_charge", nullable = false, precision = 15, scale = 2)
    private BigDecimal deliveryCharge = new BigDecimal("0.00");

    @NotNull
    @DecimalMin(value = "0.00")
    @Column(name = "total_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalAmount;

    @NotBlank
    @Size(min = 3, max = 3)
    @Column(name = "currency", nullable = false, length = 3)
    private String currency = "INR";

    @NotBlank
    @Column(name = "delivery_address_snapshot", nullable = false, columnDefinition = "TEXT")
    private String deliveryAddressSnapshot;

    @NotBlank
    @Column(name = "billing_address_snapshot", nullable = false, columnDefinition = "TEXT")
    private String billingAddressSnapshot;

    @Size(max = 500)
    @Column(name = "customer_notes", length = 500)
    private String customerNotes;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "priority", nullable = false, length = 20)
    private OrderPriority priority = OrderPriority.NORMAL;

    @Column(name = "fulfillment_deadline")
    private Instant fulfillmentDeadline;

    @Size(max = 1000)
    @Column(name = "internal_notes", length = 1000)
    private String internalNotes;

    @Column(name = "issue_flag", nullable = false)
    private boolean issueFlag = false;

    @Size(max = 500)
    @Column(name = "issue_summary", length = 500)
    private String issueSummary;

    @Size(max = 500)
    @Column(name = "amendment_notes", length = 500)
    private String amendmentNotes;

    @Column(name = "source_quotation_id")
    private Long sourceQuotationId;

    @NotNull
    @DecimalMin(value = "0.00")
    @Column(name = "cogs_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal cogsAmount = new BigDecimal("0.00");

    @NotNull
    @Column(name = "total_weight_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal totalWeightKg = new BigDecimal("0.000");

    @NotNull
    @Column(name = "taxable_subtotal", nullable = false, precision = 15, scale = 2)
    private BigDecimal taxableSubtotal = new BigDecimal("0.00");

    @NotNull
    @Column(name = "cgst_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal cgstAmount = new BigDecimal("0.00");

    @NotNull
    @Column(name = "sgst_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal sgstAmount = new BigDecimal("0.00");

    @NotNull
    @Column(name = "igst_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal igstAmount = new BigDecimal("0.00");

    @NotNull
    @Column(name = "utgst_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal utgstAmount = new BigDecimal("0.00");

    @Size(max = 100)
    @Column(name = "place_of_supply", length = 100)
    private String placeOfSupply;

    @Size(max = 20)
    @Column(name = "customer_gstin", length = 20)
    private String customerGstin;

    @Column(name = "scheduled_delivery_date")
    private LocalDate scheduledDeliveryDate;

    @NotNull
    @Column(name = "placed_at", nullable = false)
    private Instant placedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @OneToMany(mappedBy = "order", fetch = FetchType.LAZY)
    private List<OrderItem> items = new ArrayList<>();
}
