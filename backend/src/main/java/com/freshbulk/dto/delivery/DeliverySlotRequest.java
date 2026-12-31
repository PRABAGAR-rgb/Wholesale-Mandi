package com.freshbulk.dto.delivery;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalTime;

@Data
public class DeliverySlotRequest {

    @NotBlank(message = "Slot code is required")
    @Size(max = 40)
    private String slotCode;

    @NotBlank(message = "Slot label is required")
    @Size(max = 120)
    private String label;

    @NotNull(message = "Start time is required")
    private LocalTime startTime;

    @NotNull(message = "End time is required")
    private LocalTime endTime;

    @NotNull
    @Min(1)
    private Integer maxOrdersPerDay = 50;

    private Integer displayOrder = 0;

    private boolean active = true;
}
