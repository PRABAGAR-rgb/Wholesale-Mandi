package com.freshbulk.dto.delivery;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeliverySlotDto {
    private Long id;
    private String slotCode;
    private String label;
    private LocalTime startTime;
    private LocalTime endTime;
    private Integer maxOrdersPerDay;
    private Integer bookedOrdersCount;
    private Integer remainingCapacity;
    private boolean available;
    private boolean active;
}
