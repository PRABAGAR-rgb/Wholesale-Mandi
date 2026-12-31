package com.freshbulk.entity;

import com.freshbulk.enums.CodSettlementStatus;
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
import jakarta.persistence.Version;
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
        name = "cod_settlements",
        uniqueConstraints = @UniqueConstraint(name = "uk_cod_settlements_ref", columnNames = "settlement_reference")
)
public class CodSettlement extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "settlement_reference", nullable = false, length = 60)
    private String settlementReference;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "delivery_partner_id", nullable = false, foreignKey = @ForeignKey(name = "fk_cs_partner"))
    private DeliveryPartnerProfile deliveryPartner;

    @Column(name = "total_collected_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalCollectedAmount;

    @Column(name = "settled_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal settledAmount;

    @Column(name = "settlement_method", nullable = false, length = 30)
    private String settlementMethod = "CASH";

    @Column(name = "settlement_reference_external", length = 120)
    private String settlementReferenceExternal;

    @Column(name = "settlement_date", nullable = false)
    private LocalDate settlementDate = LocalDate.now();

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private CodSettlementStatus status = CodSettlementStatus.PENDING;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "verified_by", foreignKey = @ForeignKey(name = "fk_cs_verifier"))
    private User verifiedBy;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "reversal_reason", length = 500)
    private String reversalReason;

    @Column(name = "notes", length = 500)
    private String notes;

    @Version
    @Column(name = "version", nullable = false)
    private Long version = 0L;
}
