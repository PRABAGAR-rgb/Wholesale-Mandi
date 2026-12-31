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
@Table(name = "inventory_reservation_items")
public class InventoryReservationItem extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reservation_id", nullable = false, foreignKey = @ForeignKey(name = "fk_iri_reservation"))
    private InventoryReservation reservation;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_item_id", nullable = false, foreignKey = @ForeignKey(name = "fk_iri_order_item"))
    private OrderItem orderItem;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false, foreignKey = @ForeignKey(name = "fk_iri_product"))
    private Product product;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inventory_batch_id", nullable = false, foreignKey = @ForeignKey(name = "fk_iri_batch"))
    private InventoryBatch inventoryBatch;

    @NotNull
    @DecimalMin(value = "0.001")
    @Column(name = "reserved_quantity", nullable = false, precision = 15, scale = 3)
    private BigDecimal reservedQuantity;

    @NotNull
    @DecimalMin(value = "0.000")
    @Column(name = "consumed_quantity", nullable = false, precision = 15, scale = 3)
    private BigDecimal consumedQuantity = new BigDecimal("0.000");

    @NotNull
    @DecimalMin(value = "0.000")
    @Column(name = "released_quantity", nullable = false, precision = 15, scale = 3)
    private BigDecimal releasedQuantity = new BigDecimal("0.000");

    @NotBlank
    @Size(max = 30)
    @Column(name = "item_status", nullable = false, length = 30)
    private String itemStatus = "RESERVED";
}
