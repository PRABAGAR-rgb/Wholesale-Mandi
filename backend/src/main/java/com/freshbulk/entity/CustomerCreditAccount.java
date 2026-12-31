package com.freshbulk.entity;

import com.freshbulk.enums.CreditStatus;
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
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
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
        name = "customer_credit_accounts",
        uniqueConstraints = @UniqueConstraint(name = "uk_cca_customer", columnNames = "customer_id")
)
public class CustomerCreditAccount extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false, foreignKey = @ForeignKey(name = "fk_cca_customer"))
    private User customer;

    @Column(name = "credit_enabled", nullable = false)
    private boolean creditEnabled = false;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "credit_status", nullable = false, length = 30)
    private CreditStatus creditStatus = CreditStatus.NOT_APPROVED;

    @NotNull
    @DecimalMin("0.00")
    @Column(name = "credit_limit", nullable = false, precision = 15, scale = 2)
    private BigDecimal creditLimit = BigDecimal.ZERO;

    @Min(0)
    @Column(name = "credit_period_days", nullable = false)
    private int creditPeriodDays = 0;

    @Min(0)
    @Column(name = "max_overdue_grace_days", nullable = false)
    private int maxOverdueGraceDays = 0;

    @Column(name = "block_on_overdue", nullable = false)
    private boolean blockOnOverdue = true;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approved_by", foreignKey = @ForeignKey(name = "fk_cca_approver"))
    private User approvedBy;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @Size(max = 1000)
    @Column(name = "internal_notes", length = 1000)
    private String internalNotes;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;
}
