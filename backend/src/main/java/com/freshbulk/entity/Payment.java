package com.freshbulk.entity;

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
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
        name = "payments",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_payments_transaction_reference", columnNames = "transaction_reference"),
                @UniqueConstraint(name = "uk_payments_provider_payment_id", columnNames = "provider_payment_id"),
                @UniqueConstraint(name = "uk_payments_payment_reference", columnNames = "payment_reference")
        }
)
public class Payment extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false, foreignKey = @ForeignKey(name = "fk_payments_order"))
    private Order order;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "customer_id", foreignKey = @ForeignKey(name = "fk_payments_customer"))
    private User customer;

    @Size(max = 60)
    @Column(name = "payment_reference", length = 60)
    private String paymentReference;

    @Size(max = 30)
    @Column(name = "payment_provider", length = 30)
    private String paymentProvider = "MANUAL";

    @Size(max = 120)
    @Column(name = "transaction_reference", length = 120)
    private String transactionReference;

    @Size(max = 120)
    @Column(name = "provider_order_id", length = 120)
    private String providerOrderId;

    @Size(max = 120)
    @Column(name = "provider_payment_id", length = 120)
    private String providerPaymentId;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false, length = 30)
    private PaymentMethod paymentMethod;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "payment_status", nullable = false, length = 30)
    private PaymentStatus paymentStatus = PaymentStatus.PENDING;

    @NotNull
    @DecimalMin(value = "0.01")
    @Column(name = "amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @NotBlank
    @Size(min = 3, max = 3)
    @Column(name = "currency", nullable = false, length = 3)
    private String currency = "INR";

    @Column(name = "paid_at")
    private Instant paidAt;

    @Column(name = "collected_at")
    private Instant collectedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "collected_by", foreignKey = @ForeignKey(name = "fk_payments_collected_by"))
    private User collectedBy;

    @Size(max = 500)
    @Column(name = "remarks", length = 500)
    private String remarks;

    @Size(max = 500)
    @Column(name = "failure_reason", length = 500)
    private String failureReason;

    @Column(name = "expected_amount", precision = 15, scale = 2)
    private BigDecimal expectedAmount;

    @NotNull
    @Column(name = "authorized_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal authorizedAmount = new BigDecimal("0.00");

    @NotNull
    @Column(name = "captured_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal capturedAmount = new BigDecimal("0.00");

    @NotNull
    @Column(name = "refunded_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal refundedAmount = new BigDecimal("0.00");

    @NotNull
    @Column(name = "gateway_fee", nullable = false, precision = 15, scale = 2)
    private BigDecimal gatewayFee = new BigDecimal("0.00");

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "captured_at")
    private Instant capturedAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @jakarta.persistence.Version
    @Column(name = "version", nullable = false)
    private Long version = 0L;
}
