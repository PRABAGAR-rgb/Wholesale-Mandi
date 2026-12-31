package com.freshbulk.entity;

import com.freshbulk.enums.PaymentStatus;
import com.freshbulk.enums.ReconciliationStatus;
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
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "payment_reconciliation_records")
public class PaymentReconciliationRecord extends CreatedAtEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_id", nullable = false, foreignKey = @ForeignKey(name = "fk_prr_payment"))
    private Payment payment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false, foreignKey = @ForeignKey(name = "fk_prr_order"))
    private Order order;

    @Column(name = "internal_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal internalAmount = BigDecimal.ZERO;

    @Column(name = "provider_order_amount", precision = 15, scale = 2)
    private BigDecimal providerOrderAmount;

    @Column(name = "provider_authorized_amount", precision = 15, scale = 2)
    private BigDecimal providerAuthorizedAmount;

    @Column(name = "provider_captured_amount", precision = 15, scale = 2)
    private BigDecimal providerCapturedAmount;

    @Column(name = "provider_refunded_amount", precision = 15, scale = 2)
    private BigDecimal providerRefundedAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "internal_status", nullable = false, length = 30)
    private PaymentStatus internalStatus;

    @Column(name = "provider_status", length = 40)
    private String providerStatus;

    @Column(name = "issue_type", length = 60)
    private String issueType;

    @Enumerated(EnumType.STRING)
    @Column(name = "reconciliation_status", nullable = false, length = 30)
    private ReconciliationStatus reconciliationStatus = ReconciliationStatus.PENDING;

    @Column(name = "notes", length = 500)
    private String notes;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reconciled_by", foreignKey = @ForeignKey(name = "fk_prr_actor"))
    private User reconciledBy;

    @Column(name = "reconciled_at")
    private Instant reconciledAt;
}
