package com.freshbulk.dto.delivery;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeliveryZoneDto {
    private Long id;
    private String zoneName;
    private String zoneCode;
    private String city;
    private String district;
    private String state;
    private List<String> pincodes;
    private BigDecimal baseDeliveryCharge;
    private BigDecimal freeDeliveryThreshold;
    private BigDecimal minimumOrderAmount;
    private Integer estimatedDeliveryHours;
    private boolean sameDaySupported;
    private Integer cutoffHourIst;
    private boolean active;
    private Instant updatedAt;
}
