package com.freshbulk.entity;

import com.freshbulk.enums.ProductStatus;
import com.freshbulk.enums.ProductUnit;
import com.freshbulk.enums.QualityGrade;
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
import jakarta.persistence.PrePersist;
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
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
        name = "products",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_products_slug", columnNames = "slug"),
                @UniqueConstraint(name = "uk_products_sku", columnNames = "sku")
        }
)
public class Product extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "supplier_id", nullable = false, foreignKey = @ForeignKey(name = "fk_products_supplier"))
    private SupplierProfile supplier;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false, foreignKey = @ForeignKey(name = "fk_products_category"))
    private Category category;

    @NotBlank
    @Size(max = 180)
    @Column(name = "name", nullable = false, length = 180)
    private String name;

    @NotBlank
    @Size(max = 200)
    @Column(name = "slug", nullable = false, length = 200)
    private String slug;

    @NotBlank
    @Size(max = 80)
    @Column(name = "sku", nullable = false, length = 80)
    private String sku;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Size(max = 500)
    @Column(name = "short_description", length = 500)
    private String shortDescription;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "base_unit", nullable = false, length = 20)
    private ProductUnit baseUnit;

    @NotNull
    @DecimalMin(value = "0.00")
    @Column(name = "base_price", nullable = false, precision = 15, scale = 2)
    private BigDecimal basePrice;

    @NotNull
    @DecimalMin(value = "0.00")
    @Column(name = "tax_rate", nullable = false, precision = 5, scale = 2)
    private BigDecimal taxRate = new BigDecimal("0.00");

    @Size(max = 20)
    @Column(name = "hsn_code", length = 20)
    private String hsnCode;

    @NotNull
    @DecimalMin(value = "0.001")
    @Column(name = "minimum_order_quantity", nullable = false, precision = 15, scale = 3)
    private BigDecimal minimumOrderQuantity;

    @NotNull
    @DecimalMin(value = "0.001")
    @Column(name = "quantity_increment", nullable = false, precision = 15, scale = 3)
    private BigDecimal quantityIncrement;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "quality_grade", nullable = false, length = 20)
    private QualityGrade qualityGrade;

    @Size(max = 150)
    @Column(name = "origin_location", length = 150)
    private String originLocation;

    @Column(name = "is_organic", nullable = false)
    private boolean isOrganic = false;

    @Column(name = "is_featured", nullable = false)
    private boolean isFeatured = false;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "product_status", nullable = false, length = 30)
    private ProductStatus productStatus = ProductStatus.DRAFT;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "inventory_unit", nullable = false, length = 20)
    private ProductUnit inventoryUnit = ProductUnit.KG;

    @NotNull
    @DecimalMin(value = "0.001")
    @Column(name = "unit_conversion_factor", nullable = false, precision = 15, scale = 3)
    private BigDecimal unitConversionFactor = new BigDecimal("1.000");

    @NotNull
    @DecimalMin(value = "0.000")
    @Column(name = "low_stock_threshold", nullable = false, precision = 15, scale = 3)
    private BigDecimal lowStockThreshold = new BigDecimal("10.000");

    @Size(max = 500)
    @Column(name = "storage_instructions", length = 500)
    private String storageInstructions;

    @Size(max = 150)
    @Column(name = "seasonal_availability", length = 150)
    private String seasonalAvailability;

    @Size(max = 500)
    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approved_by", foreignKey = @ForeignKey(name = "fk_products_approved_by"))
    private User approvedBy;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by", foreignKey = @ForeignKey(name = "fk_products_created_by"))
    private User createdBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "updated_by", foreignKey = @ForeignKey(name = "fk_products_updated_by"))
    private User updatedBy;

    @Column(name = "last_low_stock_alert_at")
    private Instant lastLowStockAlertAt;

    @Column(name = "last_out_of_stock_alert_at")
    private Instant lastOutOfStockAlertAt;

    @Column(name = "has_pending_reapproval", nullable = false)
    private boolean hasPendingReapproval = false;

    @Column(name = "pending_changes_json", columnDefinition = "TEXT")
    private String pendingChangesJson;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @OneToMany(mappedBy = "product", fetch = FetchType.LAZY)
    private List<ProductImage> images = new ArrayList<>();

    @PrePersist
    protected void initializeProductDefaults() {
        if (this.inventoryUnit == null && this.baseUnit != null) {
            this.inventoryUnit = this.baseUnit;
        }
        if (this.unitConversionFactor == null) {
            this.unitConversionFactor = new BigDecimal("1.000");
        }
        if (this.lowStockThreshold == null) {
            this.lowStockThreshold = new BigDecimal("10.000");
        }
    }
}
