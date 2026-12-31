package com.freshbulk.entity;

import com.freshbulk.enums.FulfillmentStatus;
import com.freshbulk.enums.ProductUnit;
import com.freshbulk.enums.QualityGrade;
import com.freshbulk.enums.TaxClassification;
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
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "order_items")
public class OrderItem extends CreatedAtEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false, foreignKey = @ForeignKey(name = "fk_order_items_order"))
    private Order order;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false, foreignKey = @ForeignKey(name = "fk_order_items_product"))
    private Product product;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "supplier_id", nullable = false, foreignKey = @ForeignKey(name = "fk_order_items_supplier"))
    private SupplierProfile supplier;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "fulfillment_id", foreignKey = @ForeignKey(name = "fk_order_items_fulfillment"))
    private OrderFulfillment fulfillment;

    @NotBlank
    @Size(max = 180)
    @Column(name = "product_name_snapshot", nullable = false, length = 180)
    private String productNameSnapshot;

    @NotBlank
    @Size(max = 80)
    @Column(name = "sku_snapshot", nullable = false, length = 80)
    private String skuSnapshot;

    @Size(max = 500)
    @Column(name = "product_image_url", length = 500)
    private String productImageUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "quality_grade_snapshot", length = 20)
    private QualityGrade qualityGradeSnapshot;

    @NotNull
    @DecimalMin(value = "0.001")
    @Column(name = "quantity", nullable = false, precision = 15, scale = 3)
    private BigDecimal quantity;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "unit", nullable = false, length = 20)
    private ProductUnit unit;

    @NotNull
    @DecimalMin(value = "0.00")
    @Column(name = "base_unit_price", nullable = false, precision = 15, scale = 2)
    private BigDecimal baseUnitPrice = new BigDecimal("0.00");

    @NotNull
    @DecimalMin(value = "0.00")
    @Column(name = "unit_price", nullable = false, precision = 15, scale = 2)
    private BigDecimal unitPrice;

    @NotNull
    @DecimalMin(value = "0.00")
    @Column(name = "discount_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal discountAmount = new BigDecimal("0.00");

    @NotNull
    @DecimalMin(value = "0.00")
    @Column(name = "tax_rate", nullable = false, precision = 5, scale = 2)
    private BigDecimal taxRate = new BigDecimal("0.00");

    @NotNull
    @DecimalMin(value = "0.00")
    @Column(name = "tax_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal taxAmount = new BigDecimal("0.00");

    @Size(max = 20)
    @Column(name = "hsn_code_snapshot", length = 20)
    private String hsnCodeSnapshot;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "tax_classification_snapshot", nullable = false, length = 30)
    private TaxClassification taxClassificationSnapshot = TaxClassification.EXEMPT;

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

    @NotNull
    @DecimalMin(value = "0.00")
    @Column(name = "total_price", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalPrice;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "fulfillment_status", nullable = false, length = 30)
    private FulfillmentStatus fulfillmentStatus = FulfillmentStatus.PLACED;
}
