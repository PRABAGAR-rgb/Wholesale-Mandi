package com.freshbulk.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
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
@Table(
        name = "delivery_zones",
        uniqueConstraints = @UniqueConstraint(name = "uk_delivery_zones_code", columnNames = "zone_code")
)
public class DeliveryZone extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Size(max = 120)
    @Column(name = "zone_name", nullable = false, length = 120)
    private String zoneName;

    @NotBlank
    @Size(max = 40)
    @Column(name = "zone_code", nullable = false, length = 40)
    private String zoneCode;

    @NotBlank
    @Size(max = 100)
    @Column(name = "city", nullable = false, length = 100)
    private String city;

    @Size(max = 100)
    @Column(name = "district", length = 100)
    private String district;

    @NotBlank
    @Size(max = 100)
    @Column(name = "state", nullable = false, length = 100)
    private String state;

    @Column(name = "serviceable_pincodes", columnDefinition = "TEXT")
    private String serviceablePincodes;

    @NotNull
    @DecimalMin(value = "0.00")
    @Column(name = "base_delivery_charge", nullable = false, precision = 15, scale = 2)
    private BigDecimal baseDeliveryCharge = new BigDecimal("0.00");

    @DecimalMin(value = "0.00")
    @Column(name = "free_delivery_threshold", precision = 15, scale = 2)
    private BigDecimal freeDeliveryThreshold;

    @NotNull
    @DecimalMin(value = "0.00")
    @Column(name = "minimum_order_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal minimumOrderAmount = new BigDecimal("0.00");

    @NotNull
    @Min(1)
    @Column(name = "estimated_delivery_hours", nullable = false)
    private Integer estimatedDeliveryHours = 24;

    @Column(name = "same_day_supported", nullable = false)
    private boolean sameDaySupported = false;

    @NotNull
    @Min(0)
    @Max(23)
    @Column(name = "cutoff_hour_ist", nullable = false)
    private Integer cutoffHourIst = 14;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @NotNull
    @Column(name = "per_kg_charge", nullable = false, precision = 15, scale = 2)
    private BigDecimal perKgCharge = new BigDecimal("0.00");

    @NotNull
    @Column(name = "per_km_charge", nullable = false, precision = 15, scale = 2)
    private BigDecimal perKmCharge = new BigDecimal("0.00");

    @Column(name = "max_delivery_distance_km", precision = 10, scale = 2)
    private BigDecimal maxDeliveryDistanceKm;

    @NotNull
    @Column(name = "minimum_delivery_charge", nullable = false, precision = 15, scale = 2)
    private BigDecimal minimumDeliveryCharge = new BigDecimal("0.00");

    @Column(name = "bulk_order_threshold", precision = 15, scale = 2)
    private BigDecimal bulkOrderThreshold;

    @Column(name = "bulk_delivery_charge", precision = 15, scale = 2)
    private BigDecimal bulkDeliveryCharge;
}
