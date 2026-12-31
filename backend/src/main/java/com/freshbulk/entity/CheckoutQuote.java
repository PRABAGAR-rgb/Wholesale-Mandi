package com.freshbulk.entity;

import com.freshbulk.enums.DeliveryMethod;
import com.freshbulk.enums.PaymentMethod;
import com.freshbulk.enums.QuoteStatus;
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
import jakarta.persistence.UniqueConstraint;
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
        name = "checkout_quotes",
        uniqueConstraints = @UniqueConstraint(name = "uk_checkout_quotes_token", columnNames = "quote_token")
)
public class CheckoutQuote extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Size(max = 64)
    @Column(name = "quote_token", nullable = false, length = 64)
    private String quoteToken;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, foreignKey = @ForeignKey(name = "fk_checkout_quotes_user"))
    private User user;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cart_id", nullable = false, foreignKey = @ForeignKey(name = "fk_checkout_quotes_cart"))
    private Cart cart;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "address_id", foreignKey = @ForeignKey(name = "fk_checkout_quotes_address"))
    private Address address;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "delivery_zone_id", foreignKey = @ForeignKey(name = "fk_checkout_quotes_zone"))
    private DeliveryZone deliveryZone;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "delivery_slot_id", foreignKey = @ForeignKey(name = "fk_checkout_quotes_slot"))
    private DeliverySlot deliverySlot;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "delivery_method", nullable = false, length = 30)
    private DeliveryMethod deliveryMethod;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false, length = 30)
    private PaymentMethod paymentMethod = PaymentMethod.CASH_ON_DELIVERY;

    @Column(name = "scheduled_delivery_date")
    private LocalDate scheduledDeliveryDate;

    @NotNull
    @Column(name = "base_subtotal", nullable = false, precision = 15, scale = 2)
    private BigDecimal baseSubtotal;

    @NotNull
    @Column(name = "subtotal", nullable = false, precision = 15, scale = 2)
    private BigDecimal subtotal;

    @NotNull
    @Column(name = "discount_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal discountAmount;

    @NotNull
    @Column(name = "tax_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal taxAmount;

    @NotNull
    @Column(name = "delivery_charge", nullable = false, precision = 15, scale = 2)
    private BigDecimal deliveryCharge;

    @NotNull
    @Column(name = "total_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalAmount;

    @NotBlank
    @Size(min = 3, max = 3)
    @Column(name = "currency", nullable = false, length = 3)
    private String currency = "INR";

    @NotBlank
    @Size(max = 128)
    @Column(name = "quote_hash", nullable = false, length = 128)
    private String quoteHash;

    @NotBlank
    @Column(name = "line_items_json", nullable = false, columnDefinition = "TEXT")
    private String lineItemsJson;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private QuoteStatus status = QuoteStatus.ACTIVE;

    @NotNull
    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;
}
