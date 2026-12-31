package com.freshbulk.service;

import com.freshbulk.config.OrderProperties;
import com.freshbulk.dto.delivery.DeliverySlotDto;
import com.freshbulk.dto.delivery.DeliverySlotRequest;
import com.freshbulk.dto.delivery.DeliveryZoneDto;
import com.freshbulk.dto.delivery.DeliveryZoneRequest;
import com.freshbulk.dto.delivery.ServiceabilityResponse;
import com.freshbulk.entity.DeliverySlot;
import com.freshbulk.entity.DeliveryZone;
import com.freshbulk.enums.DeliveryMethod;
import com.freshbulk.enums.OrderStatus;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.DuplicateResourceException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.repository.DeliverySlotRepository;
import com.freshbulk.repository.DeliveryZoneRepository;
import com.freshbulk.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Validates Indian 6-digit PIN code serviceability, delivery charges, scheduled date cutoff rules,
 * and Admin-managed delivery zones and time slots.
 */
@Service
@RequiredArgsConstructor
public class DeliveryServiceabilityService {

    private static final Pattern INDIAN_PIN_PATTERN = Pattern.compile("^[1-9][0-9]{5}$");
    private static final Set<OrderStatus> EXCLUDED_SLOT_STATUSES = EnumSet.of(
            OrderStatus.CANCELLED,
            OrderStatus.REJECTED,
            OrderStatus.EXPIRED
    );

    private final DeliveryZoneRepository zoneRepository;
    private final DeliverySlotRepository slotRepository;
    private final OrderRepository orderRepository;
    private final OrderProperties orderProperties;

    @Transactional(readOnly = true)
    public ServiceabilityResponse checkServiceability(String postalCode, BigDecimal subtotal, LocalDate requestedDate) {
        String normalizedPin = postalCode != null ? postalCode.trim() : "";
        if (!INDIAN_PIN_PATTERN.matcher(normalizedPin).matches()) {
            return ServiceabilityResponse.builder()
                    .serviceable(false)
                    .postalCode(normalizedPin)
                    .message("Enter a valid 6-digit Indian PIN code (e.g., 600092).")
                    .selfPickupAddress(orderProperties.getSelfPickupAddress())
                    .availableSlots(List.of())
                    .build();
        }

        Optional<DeliveryZone> zoneOpt = findActiveZoneByPostalCode(normalizedPin);
        if (zoneOpt.isEmpty()) {
            return ServiceabilityResponse.builder()
                    .serviceable(false)
                    .postalCode(normalizedPin)
                    .message("Delivery is currently unavailable for PIN code " + normalizedPin
                            + ". You may choose another serviceable address or Self Pickup from our wholesale mandi yard.")
                    .selfPickupAddress(orderProperties.getSelfPickupAddress())
                    .availableSlots(List.of())
                    .build();
        }

        DeliveryZone zone = zoneOpt.get();
        BigDecimal safeSubtotal = subtotal != null ? subtotal.max(BigDecimal.ZERO) : BigDecimal.ZERO;
        BigDecimal charge = calculateDeliveryCharge(DeliveryMethod.STANDARD, zone, safeSubtotal);
        LocalDate earliestDate = resolveEarliestDeliveryDate(zone);
        LocalDate slotCheckDate = requestedDate != null && !requestedDate.isBefore(earliestDate)
                ? requestedDate : earliestDate;

        List<DeliverySlotDto> slots = getAvailableSlotsForDate(slotCheckDate);

        String message = "Serviceable under " + zone.getZoneName() + " (" + zone.getCity() + ").";
        if (zone.getFreeDeliveryThreshold() != null
                && safeSubtotal.compareTo(zone.getFreeDeliveryThreshold()) < 0) {
            BigDecimal diff = zone.getFreeDeliveryThreshold().subtract(safeSubtotal).setScale(2, RoundingMode.HALF_UP);
            message += " Add Rs. " + diff + " more for free wholesale delivery.";
        } else if (charge.compareTo(BigDecimal.ZERO) == 0) {
            message += " Eligible for FREE wholesale delivery!";
        }

        return ServiceabilityResponse.builder()
                .serviceable(true)
                .postalCode(normalizedPin)
                .message(message)
                .zoneId(zone.getId())
                .zoneName(zone.getZoneName())
                .zoneCode(zone.getZoneCode())
                .city(zone.getCity())
                .state(zone.getState())
                .baseDeliveryCharge(zone.getBaseDeliveryCharge())
                .freeDeliveryThreshold(zone.getFreeDeliveryThreshold())
                .calculatedDeliveryCharge(charge)
                .minimumOrderAmount(zone.getMinimumOrderAmount())
                .estimatedDeliveryHours(zone.getEstimatedDeliveryHours())
                .sameDaySupported(zone.isSameDaySupported())
                .earliestDeliveryDate(earliestDate)
                .selfPickupAddress(orderProperties.getSelfPickupAddress())
                .availableSlots(slots)
                .build();
    }

    @Transactional(readOnly = true)
    public Optional<DeliveryZone> findActiveZoneByPostalCode(String postalCode) {
        if (!StringUtils.hasText(postalCode)) {
            return Optional.empty();
        }
        String normalized = postalCode.trim();
        for (DeliveryZone zone : zoneRepository.findByIsActiveTrueOrderByZoneNameAsc()) {
            if (parsePincodes(zone.getServiceablePincodes()).contains(normalized)) {
                return Optional.of(zone);
            }
        }
        return Optional.empty();
    }

    public BigDecimal calculateDeliveryCharge(DeliveryMethod deliveryMethod, DeliveryZone zone, BigDecimal wholesaleSubtotal) {
        if (deliveryMethod == DeliveryMethod.SELF_PICKUP || zone == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal safeSubtotal = wholesaleSubtotal != null ? wholesaleSubtotal : BigDecimal.ZERO;
        if (zone.getFreeDeliveryThreshold() != null
                && safeSubtotal.compareTo(zone.getFreeDeliveryThreshold()) >= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return zone.getBaseDeliveryCharge().setScale(2, RoundingMode.HALF_UP);
    }

    public LocalDate resolveEarliestDeliveryDate(DeliveryZone zone) {
        ZoneId ist = ZoneId.of(orderProperties.getBusinessTimezone());
        ZonedDateTime nowIst = ZonedDateTime.now(ist);
        LocalDate todayIst = nowIst.toLocalDate();
        if (zone != null && zone.isSameDaySupported() && nowIst.getHour() < zone.getCutoffHourIst()) {
            return todayIst;
        }
        return todayIst.plusDays(1);
    }

    @Transactional(readOnly = true)
    public List<DeliverySlotDto> getAvailableSlotsForDate(LocalDate deliveryDate) {
        LocalDate targetDate = deliveryDate != null
                ? deliveryDate
                : LocalDate.now(ZoneId.of(orderProperties.getBusinessTimezone())).plusDays(1);

        return slotRepository.findByIsActiveTrueOrderByDisplayOrderAsc().stream()
                .map(slot -> {
                    int booked = (int) orderRepository.countByScheduledDeliveryDateAndDeliverySlotIdAndOrderStatusNotIn(
                            targetDate, slot.getId(), EXCLUDED_SLOT_STATUSES);
                    int remaining = Math.max(0, slot.getMaxOrdersPerDay() - booked);
                    return DeliverySlotDto.builder()
                            .id(slot.getId())
                            .slotCode(slot.getSlotCode())
                            .label(slot.getLabel())
                            .startTime(slot.getStartTime())
                            .endTime(slot.getEndTime())
                            .maxOrdersPerDay(slot.getMaxOrdersPerDay())
                            .bookedOrdersCount(booked)
                            .remainingCapacity(remaining)
                            .available(remaining > 0)
                            .active(slot.isActive())
                            .build();
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public List<DeliveryZoneDto> listZones(boolean includeInactive) {
        List<DeliveryZone> zones = includeInactive
                ? zoneRepository.findAllByOrderByZoneNameAsc()
                : zoneRepository.findByIsActiveTrueOrderByZoneNameAsc();
        return zones.stream().map(this::toZoneDto).toList();
    }

    @Transactional(readOnly = true)
    public List<DeliverySlotDto> listAllSlots() {
        LocalDate tomorrowIst = LocalDate.now(ZoneId.of(orderProperties.getBusinessTimezone())).plusDays(1);
        return slotRepository.findAllByOrderByDisplayOrderAsc().stream()
                .map(slot -> {
                    int booked = (int) orderRepository.countByScheduledDeliveryDateAndDeliverySlotIdAndOrderStatusNotIn(
                            tomorrowIst, slot.getId(), EXCLUDED_SLOT_STATUSES);
                    int remaining = Math.max(0, slot.getMaxOrdersPerDay() - booked);
                    return DeliverySlotDto.builder()
                            .id(slot.getId())
                            .slotCode(slot.getSlotCode())
                            .label(slot.getLabel())
                            .startTime(slot.getStartTime())
                            .endTime(slot.getEndTime())
                            .maxOrdersPerDay(slot.getMaxOrdersPerDay())
                            .bookedOrdersCount(booked)
                            .remainingCapacity(remaining)
                            .available(slot.isActive() && remaining > 0)
                            .active(slot.isActive())
                            .build();
                })
                .toList();
    }

    @Transactional
    public DeliveryZoneDto createZone(DeliveryZoneRequest req) {
        String normalizedCode = req.getZoneCode().trim().toUpperCase(Locale.ROOT);
        if (zoneRepository.existsByZoneCode(normalizedCode)) {
            throw new DuplicateResourceException("Delivery zone code already exists: " + normalizedCode);
        }
        DeliveryZone zone = new DeliveryZone();
        applyZoneRequest(zone, req, normalizedCode);
        return toZoneDto(zoneRepository.save(zone));
    }

    @Transactional
    public DeliveryZoneDto updateZone(Long id, DeliveryZoneRequest req) {
        DeliveryZone zone = zoneRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery zone not found: " + id));
        String normalizedCode = req.getZoneCode().trim().toUpperCase(Locale.ROOT);
        zoneRepository.findByZoneCode(normalizedCode)
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new DuplicateResourceException("Delivery zone code already exists: " + normalizedCode);
                });
        applyZoneRequest(zone, req, normalizedCode);
        return toZoneDto(zoneRepository.save(zone));
    }

    @Transactional
    public DeliveryZoneDto toggleZoneStatus(Long id, boolean active) {
        DeliveryZone zone = zoneRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery zone not found: " + id));
        zone.setActive(active);
        return toZoneDto(zoneRepository.save(zone));
    }

    @Transactional
    public DeliverySlotDto upsertSlot(Long id, DeliverySlotRequest req) {
        if (!req.getEndTime().isAfter(req.getStartTime())) {
            throw new BadRequestException("Slot end time must be after start time");
        }
        DeliverySlot slot = id != null
                ? slotRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Delivery slot not found: " + id))
                : new DeliverySlot();

        String normalizedCode = req.getSlotCode().trim().toUpperCase(Locale.ROOT);
        slotRepository.findBySlotCode(normalizedCode)
                .filter(existing -> id == null || !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new DuplicateResourceException("Slot code already exists: " + normalizedCode);
                });

        slot.setSlotCode(normalizedCode);
        slot.setLabel(req.getLabel().trim());
        slot.setStartTime(req.getStartTime());
        slot.setEndTime(req.getEndTime());
        slot.setMaxOrdersPerDay(req.getMaxOrdersPerDay());
        slot.setDisplayOrder(req.getDisplayOrder() != null ? req.getDisplayOrder() : 0);
        slot.setActive(req.isActive());

        DeliverySlot saved = slotRepository.save(slot);
        return DeliverySlotDto.builder()
                .id(saved.getId())
                .slotCode(saved.getSlotCode())
                .label(saved.getLabel())
                .startTime(saved.getStartTime())
                .endTime(saved.getEndTime())
                .maxOrdersPerDay(saved.getMaxOrdersPerDay())
                .bookedOrdersCount(0)
                .remainingCapacity(saved.getMaxOrdersPerDay())
                .available(saved.isActive())
                .active(saved.isActive())
                .build();
    }

    public DeliveryZoneDto toZoneDto(DeliveryZone zone) {
        return DeliveryZoneDto.builder()
                .id(zone.getId())
                .zoneName(zone.getZoneName())
                .zoneCode(zone.getZoneCode())
                .city(zone.getCity())
                .district(zone.getDistrict())
                .state(zone.getState())
                .pincodes(parsePincodes(zone.getServiceablePincodes()))
                .baseDeliveryCharge(zone.getBaseDeliveryCharge())
                .freeDeliveryThreshold(zone.getFreeDeliveryThreshold())
                .minimumOrderAmount(zone.getMinimumOrderAmount())
                .estimatedDeliveryHours(zone.getEstimatedDeliveryHours())
                .sameDaySupported(zone.isSameDaySupported())
                .cutoffHourIst(zone.getCutoffHourIst())
                .active(zone.isActive())
                .updatedAt(zone.getUpdatedAt())
                .build();
    }

    private void applyZoneRequest(DeliveryZone zone, DeliveryZoneRequest req, String normalizedCode) {
        List<String> validPins = req.getPincodes() == null ? List.of()
                : req.getPincodes().stream()
                .filter(StringUtils::hasText)
                .map(String::trim)
                .distinct()
                .peek(pin -> {
                    if (!INDIAN_PIN_PATTERN.matcher(pin).matches()) {
                        throw new BadRequestException("Invalid 6-digit Indian PIN code: " + pin);
                    }
                })
                .toList();
        if (validPins.isEmpty()) {
            throw new BadRequestException("At least one valid 6-digit PIN code is required");
        }

        zone.setZoneName(req.getZoneName().trim());
        zone.setZoneCode(normalizedCode);
        zone.setCity(req.getCity().trim());
        zone.setDistrict(StringUtils.hasText(req.getDistrict()) ? req.getDistrict().trim() : null);
        zone.setState(req.getState().trim());
        zone.setServiceablePincodes(String.join(",", validPins));
        zone.setBaseDeliveryCharge(req.getBaseDeliveryCharge().setScale(2, RoundingMode.HALF_UP));
        zone.setFreeDeliveryThreshold(req.getFreeDeliveryThreshold() != null
                ? req.getFreeDeliveryThreshold().setScale(2, RoundingMode.HALF_UP) : null);
        zone.setMinimumOrderAmount(req.getMinimumOrderAmount().setScale(2, RoundingMode.HALF_UP));
        zone.setEstimatedDeliveryHours(req.getEstimatedDeliveryHours());
        zone.setSameDaySupported(req.isSameDaySupported());
        zone.setCutoffHourIst(req.getCutoffHourIst());
        zone.setActive(req.isActive());
    }

    private List<String> parsePincodes(String raw) {
        if (!StringUtils.hasText(raw)) {
            return List.of();
        }
        return Arrays.stream(raw.split("[,\\s;]+"))
                .map(String::trim)
                .filter(INDIAN_PIN_PATTERN.asMatchPredicate())
                .distinct()
                .collect(Collectors.toList());
    }
}
