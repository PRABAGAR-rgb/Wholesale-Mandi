package com.freshbulk.service;

import com.freshbulk.dto.phase8.DeliveryPhase8Dtos;
import com.freshbulk.entity.DeliveryZone;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;

/**
 * Dynamic wholesale delivery fee engine combining zone flat fee, free-delivery thresholds,
 * weight-based charges, distance charges, and authorized admin overrides.
 */
@Service
@RequiredArgsConstructor
public class DeliveryChargeService {

    private final DeliveryServiceabilityService serviceabilityService;

    @Transactional(readOnly = true)
    public DeliveryPhase8Dtos.DeliveryChargeCalculationDto calculateCharge(
            DeliveryPhase8Dtos.CalculateChargeRequest req
    ) {
        if (req.getManualOverrideCharge() != null && req.getManualOverrideCharge().compareTo(BigDecimal.ZERO) >= 0) {
            BigDecimal override = req.getManualOverrideCharge().setScale(2, RoundingMode.HALF_UP);
            return DeliveryPhase8Dtos.DeliveryChargeCalculationDto.builder()
                    .serviceable(true)
                    .zoneName("Manual Override")
                    .calculatedCharge(override)
                    .breakdown("Authorized manual delivery fee override: INR " + override)
                    .build();
        }

        Optional<DeliveryZone> zoneOpt = serviceabilityService.findActiveZoneByPostalCode(req.getPostalCode());
        if (zoneOpt.isEmpty()) {
            return DeliveryPhase8Dtos.DeliveryChargeCalculationDto.builder()
                    .serviceable(false)
                    .calculatedCharge(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                    .breakdown("Postal code " + req.getPostalCode() + " is not currently covered by an active delivery zone.")
                    .build();
        }

        DeliveryZone zone = zoneOpt.get();
        BigDecimal subtotal = req.getSubtotal() != null ? req.getSubtotal() : BigDecimal.ZERO;
        if (zone.getFreeDeliveryThreshold() != null && subtotal.compareTo(zone.getFreeDeliveryThreshold()) >= 0) {
            return DeliveryPhase8Dtos.DeliveryChargeCalculationDto.builder()
                    .serviceable(true)
                    .zoneName(zone.getZoneName())
                    .calculatedCharge(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                    .freeDeliveryThreshold(zone.getFreeDeliveryThreshold())
                    .breakdown("Free wholesale delivery applied (subtotal >= INR " + zone.getFreeDeliveryThreshold() + ").")
                    .build();
        }

        BigDecimal base = zone.getBaseDeliveryCharge() != null ? zone.getBaseDeliveryCharge() : BigDecimal.ZERO;
        BigDecimal weightKg = req.getTotalWeightKg() != null ? req.getTotalWeightKg().max(BigDecimal.ZERO) : BigDecimal.ZERO;
        BigDecimal perKg = zone.getPerKgCharge() != null ? zone.getPerKgCharge() : BigDecimal.ZERO;
        BigDecimal weightCharge = weightKg.multiply(perKg).setScale(2, RoundingMode.HALF_UP);

        BigDecimal distKm = req.getDistanceKm() != null ? req.getDistanceKm().max(BigDecimal.ZERO) : BigDecimal.ZERO;
        BigDecimal perKm = zone.getPerKmCharge() != null ? zone.getPerKmCharge() : BigDecimal.ZERO;
        BigDecimal distCharge = distKm.multiply(perKm).setScale(2, RoundingMode.HALF_UP);

        BigDecimal total = base.add(weightCharge).add(distCharge).setScale(2, RoundingMode.HALF_UP);
        String breakdown = "Base: INR " + base
                + (weightCharge.compareTo(BigDecimal.ZERO) > 0 ? " + Weight (" + weightKg + " kg): INR " + weightCharge : "")
                + (distCharge.compareTo(BigDecimal.ZERO) > 0 ? " + Distance (" + distKm + " km): INR " + distCharge : "");

        return DeliveryPhase8Dtos.DeliveryChargeCalculationDto.builder()
                .serviceable(true)
                .zoneName(zone.getZoneName())
                .calculatedCharge(total)
                .freeDeliveryThreshold(zone.getFreeDeliveryThreshold())
                .breakdown(breakdown)
                .build();
    }
}
