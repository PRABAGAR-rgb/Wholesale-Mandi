package com.freshbulk.entity;

import com.freshbulk.enums.QuotationStatus;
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
        name = "quotation_versions",
        uniqueConstraints = @UniqueConstraint(name = "uk_quotation_versions_num", columnNames = {"quotation_id", "version_number"})
)
public class QuotationVersion extends CreatedAtEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "quotation_id", nullable = false, foreignKey = @ForeignKey(name = "fk_qtv_qt"))
    private QuotationRequest quotation;

    @Column(name = "version_number", nullable = false)
    private int versionNumber;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "status_snapshot", nullable = false, length = 30)
    private QuotationStatus statusSnapshot;

    @NotNull
    @DecimalMin("0.00")
    @Column(name = "offered_subtotal", nullable = false, precision = 15, scale = 2)
    private BigDecimal offeredSubtotal = BigDecimal.ZERO;

    @NotNull
    @DecimalMin("0.00")
    @Column(name = "offered_discount", nullable = false, precision = 15, scale = 2)
    private BigDecimal offeredDiscount = BigDecimal.ZERO;

    @NotNull
    @DecimalMin("0.00")
    @Column(name = "offered_total", nullable = false, precision = 15, scale = 2)
    private BigDecimal offeredTotal = BigDecimal.ZERO;

    @Column(name = "valid_until")
    private Instant validUntil;

    @Size(max = 1000)
    @Column(name = "notes", length = 1000)
    private String notes;

    @Column(name = "items_snapshot_json", columnDefinition = "TEXT")
    private String itemsSnapshotJson;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by", foreignKey = @ForeignKey(name = "fk_qtv_creator"))
    private User createdBy;
}
