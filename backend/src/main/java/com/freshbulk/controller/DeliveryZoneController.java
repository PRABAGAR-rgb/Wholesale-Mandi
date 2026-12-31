package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.delivery.DeliverySlotDto;
import com.freshbulk.dto.delivery.DeliveryZoneDto;
import com.freshbulk.dto.delivery.ServiceabilityResponse;
import com.freshbulk.service.DeliveryServiceabilityService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/delivery-zones")
@RequiredArgsConstructor
@Tag(name = "Delivery Serviceability", description = "Public PIN code serviceability and delivery slot availability")
public class DeliveryZoneController {

    private final DeliveryServiceabilityService serviceabilityService;

    @GetMapping("/serviceability")
    @Operation(summary = "Check PIN code serviceability, delivery fee threshold, and earliest delivery date")
    public ResponseEntity<ApiResponse<ServiceabilityResponse>> checkServiceability(
            @RequestParam String postalCode,
            @RequestParam(required = false) BigDecimal subtotal,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate deliveryDate
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Serviceability evaluated",
                serviceabilityService.checkServiceability(postalCode, subtotal, deliveryDate)
        ));
    }

    @GetMapping("/slots")
    @Operation(summary = "List active wholesale delivery time slots with remaining capacity for a date")
    public ResponseEntity<ApiResponse<List<DeliverySlotDto>>> getSlotsForDate(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate deliveryDate
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Delivery slots retrieved",
                serviceabilityService.getAvailableSlotsForDate(deliveryDate)
        ));
    }

    @GetMapping
    @Operation(summary = "List active wholesale delivery service zones")
    public ResponseEntity<ApiResponse<List<DeliveryZoneDto>>> listActiveZones() {
        return ResponseEntity.ok(ApiResponse.ok(
                "Active delivery zones retrieved",
                serviceabilityService.listZones(false)
        ));
    }
}
