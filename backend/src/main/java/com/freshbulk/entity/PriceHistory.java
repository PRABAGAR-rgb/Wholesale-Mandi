package com.freshbulk.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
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
@Table(name = "price_history")
public class PriceHistory extends CreatedAtEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false, foreignKey = @ForeignKey(name = "fk_price_history_product"))
    private Product product;

    @NotNull
    @DecimalMin(value = "0.00")
    @Column(name = "old_price", nullable = false, precision = 15, scale = 2)
    private BigDecimal oldPrice;

    @NotNull
    @DecimalMin(value = "0.00")
    @Column(name = "new_price", nullable = false, precision = 15, scale = 2)
    private BigDecimal newPrice;

    @NotNull
    @Column(name = "price_difference", nullable = false, precision = 15, scale = 2)
    private BigDecimal priceDifference = BigDecimal.ZERO;

    @DecimalMin(value = "0.00")
    @Column(name = "market_reference_price", precision = 15, scale = 2)
    private BigDecimal marketReferencePrice;

    @Size(max = 100)
    @Column(name = "price_source", nullable = false, length = 100)
    private String priceSource = "Arun Wholesale Mandi";

    @Column(name = "scheduled_for")
    private Instant scheduledFor;

    @Column(name = "is_applied", nullable = false)
    private boolean isApplied = true;

    @NotNull
    @Column(name = "effective_at", nullable = false)
    private Instant effectiveAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "changed_by", foreignKey = @ForeignKey(name = "fk_price_history_user"))
    private User changedBy;

    @Size(max = 255)
    @Column(name = "reason", length = 255)
    private String reason;

    @PrePersist
    protected void initializePriceDifference() {
        if (this.priceDifference == null && this.newPrice != null && this.oldPrice != null) {
            this.priceDifference = this.newPrice.subtract(this.oldPrice);
        }
        if (this.priceSource == null || this.priceSource.isBlank()) {
            this.priceSource = "Arun Wholesale Mandi";
        }
    }
}
