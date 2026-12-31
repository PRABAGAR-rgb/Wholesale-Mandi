package com.freshbulk.dto.delivery;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServiceabilityResponse {
    private boolean serviceable;
    private String postalCode;
    private String message;
    private Long zoneId;
    private String zoneName;
    private String zoneCode;
    private String city;
    private String state;
    private BigDecimal baseDeliveryCharge;
    private BigDecimal freeDeliveryThreshold;
    private BigDecimal calculatedDeliveryCharge;
    private BigDecimal minimumOrderAmount;
    private Integer estimatedDeliveryHours;
    private boolean sameDaySupported;
    private LocalDate earliestDeliveryDate;
    private String selfPickupAddress;
    private List<DeliverySlotDto> availableSlots;
}
