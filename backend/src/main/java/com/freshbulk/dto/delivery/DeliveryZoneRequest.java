package com.freshbulk.dto.delivery;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class DeliveryZoneRequest {

    @NotBlank(message = "Zone name is required")
    @Size(max = 120)
    private String zoneName;

    @NotBlank(message = "Zone code is required")
    @Size(max = 40)
    private String zoneCode;

    @NotBlank(message = "City is required")
    @Size(max = 100)
    private String city;

    @Size(max = 100)
    private String district;

    @NotBlank(message = "State is required")
    @Size(max = 100)
    private String state;

    private List<String> pincodes;

    @NotNull(message = "Base delivery charge is required")
    @DecimalMin(value = "0.00")
    private BigDecimal baseDeliveryCharge;

    @DecimalMin(value = "0.00")
    private BigDecimal freeDeliveryThreshold;

    @NotNull(message = "Minimum order amount is required")
    @DecimalMin(value = "0.00")
    private BigDecimal minimumOrderAmount;

    @NotNull
    @Min(1)
    private Integer estimatedDeliveryHours;

    private boolean sameDaySupported = false;

    @NotNull
    @Min(0)
    @Max(23)
    private Integer cutoffHourIst = 14;

    private boolean active = true;
}
