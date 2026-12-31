package com.freshbulk.service;

import com.freshbulk.config.DeliveryPhase8Properties;
import com.freshbulk.dto.phase8.DeliveryPhase8Dtos;
import com.freshbulk.entity.Delivery;
import com.freshbulk.entity.DeliveryLocationUpdate;
import com.freshbulk.entity.DeliveryPartnerProfile;
import com.freshbulk.entity.Invoice;
import com.freshbulk.entity.Order;
import com.freshbulk.enums.DeliveryStatus;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.ForbiddenActionException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.repository.DeliveryLocationUpdateRepository;
import com.freshbulk.repository.DeliveryOtpRepository;
import com.freshbulk.repository.DeliveryPartnerProfileRepository;
import com.freshbulk.repository.DeliveryRepository;
import com.freshbulk.repository.DeliveryStatusHistoryRepository;
import com.freshbulk.repository.InvoiceRepository;
import com.freshbulk.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Set;

/**
 * Handles opt-in browser Geolocation GPS coordinates from assigned delivery partners
 * and customer-authorized order tracking timeline queries.
 */
@Service
@RequiredArgsConstructor
public class DeliveryTrackingService {

    private static final Set<DeliveryStatus> TRACKABLE_PARTNER_STATUSES = Set.of(
            DeliveryStatus.ASSIGNED,
            DeliveryStatus.ACCEPTED,
            DeliveryStatus.READY_FOR_PICKUP,
            DeliveryStatus.PICKED_UP,
            DeliveryStatus.IN_TRANSIT,
            DeliveryStatus.OUT_FOR_DELIVERY,
            DeliveryStatus.ARRIVED
    );

    private final DeliveryPhase8Properties deliveryProperties;
    private final DeliveryRepository deliveryRepository;
    private final DeliveryPartnerProfileRepository partnerProfileRepository;
    private final DeliveryLocationUpdateRepository locationRepository;
    private final DeliveryStatusHistoryRepository statusHistoryRepository;
    private final DeliveryOtpRepository otpRepository;
    private final OrderRepository orderRepository;
    private final InvoiceRepository invoiceRepository;

    @Transactional
    public DeliveryPhase8Dtos.DeliveryLocationDto submitPartnerLocation(
            Long deliveryId,
            Long partnerUserId,
            DeliveryPhase8Dtos.LocationSubmissionRequest req
    ) {
        Delivery delivery = deliveryRepository.findById(deliveryId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery not found: " + deliveryId));
        DeliveryPartnerProfile partner = partnerProfileRepository.findByUserId(partnerUserId)
                .orElseThrow(() -> new ForbiddenActionException("Delivery partner profile not found."));
        if (delivery.getDeliveryPartner() == null || !delivery.getDeliveryPartner().getId().equals(partner.getId())) {
            throw new ForbiddenActionException("You are not assigned to this delivery.");
        }
        if (!TRACKABLE_PARTNER_STATUSES.contains(delivery.getDeliveryStatus())) {
            throw new BadRequestException("Location updates are only allowed for active deliveries.");
        }

        DeliveryLocationUpdate update = new DeliveryLocationUpdate();
        update.setDelivery(delivery);
        update.setDeliveryPartner(partner);
        update.setLatitude(req.getLatitude());
        update.setLongitude(req.getLongitude());
        update.setAccuracyMeters(req.getAccuracyMeters());
        update.setRecordedAt(Instant.now());
        update = locationRepository.save(update);

        if (locationRepository.countByDeliveryId(deliveryId) > deliveryProperties.getMaxLocationHistoryPerDelivery()) {
            List<Long> keepIds = locationRepository.findTop50ByDeliveryIdOrderByRecordedAtDesc(deliveryId).stream()
                    .map(DeliveryLocationUpdate::getId)
                    .toList();
            if (!keepIds.isEmpty()) {
                locationRepository.deleteByDeliveryIdAndIdNotIn(deliveryId, keepIds);
            }
        }

        return toLocationDto(update);
    }

    @Transactional(readOnly = true)
    public DeliveryPhase8Dtos.OrderTrackingDto getOrderTracking(Long orderId, Long requesterId, boolean isAdmin) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));
        return buildTrackingDto(order, requesterId, isAdmin);
    }

    @Transactional(readOnly = true)
    public DeliveryPhase8Dtos.OrderTrackingDto getOrderTrackingByNumber(String orderNumber, Long requesterId, boolean isAdmin) {
        Order order = orderRepository.findByOrderNumber(orderNumber.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderNumber));
        return buildTrackingDto(order, requesterId, isAdmin);
    }

    private DeliveryPhase8Dtos.OrderTrackingDto buildTrackingDto(Order order, Long requesterId, boolean isAdmin) {
        if (!isAdmin && !order.getCustomer().getId().equals(requesterId)) {
            throw new ForbiddenActionException("You are not authorized to view tracking details for this order.");
        }
        Delivery delivery = deliveryRepository.findTopByOrderIdOrderByCreatedAtDesc(order.getId()).orElse(null);
        Invoice invoice = invoiceRepository.findByOrderId(order.getId()).orElse(null);

        DeliveryPhase8Dtos.DeliveryLocationDto latestLoc = null;
        List<DeliveryPhase8Dtos.DeliveryStatusHistoryDto> timeline = List.of();
        boolean otpActive = false;
        Instant otpExpiresAt = null;

        if (delivery != null) {
            latestLoc = locationRepository.findTopByDeliveryIdOrderByRecordedAtDesc(delivery.getId())
                    .map(this::toLocationDto)
                    .orElse(null);
            timeline = statusHistoryRepository.findByDeliveryIdOrderByCreatedAtAsc(delivery.getId()).stream()
                    .map(h -> DeliveryPhase8Dtos.DeliveryStatusHistoryDto.builder()
                            .previousStatus(h.getPreviousStatus())
                            .newStatus(h.getNewStatus())
                            .actorRole(h.getActorRole())
                            .remarks(h.getRemarks())
                            .createdAt(h.getCreatedAt())
                            .build())
                    .toList();
            var activeOtp = otpRepository.findActiveOtp(delivery.getId()).orElse(null);
            if (activeOtp != null && activeOtp.getExpiresAt().isAfter(Instant.now())) {
                otpActive = true;
                otpExpiresAt = activeOtp.getExpiresAt();
            }
        }

        String partnerVehicle = (delivery != null && delivery.getDeliveryPartner() != null)
                ? delivery.getDeliveryPartner().getVehicleType() + " (" + delivery.getDeliveryPartner().getVehicleNumber() + ")"
                : null;

        return DeliveryPhase8Dtos.OrderTrackingDto.builder()
                .orderId(order.getId())
                .orderNumber(order.getOrderNumber())
                .orderStatus(order.getOrderStatus().name())
                .paymentStatus(order.getPaymentStatus().name())
                .deliveryTrackingNumber(delivery != null ? delivery.getTrackingNumber() : null)
                .deliveryStatus(delivery != null ? delivery.getDeliveryStatus() : null)
                .deliverySlotLabel(order.getScheduledSlotLabel())
                .estimatedDeliveryTime(delivery != null ? delivery.getEstimatedDeliveryTime() : null)
                .deliveryPartnerName(delivery != null && delivery.getDeliveryPartner() != null
                        ? delivery.getDeliveryPartner().getUser().getFullName() : null)
                .deliveryPartnerVehicle(partnerVehicle)
                .deliveryAddressSnapshot(order.getDeliveryAddressSnapshot())
                .invoiceId(invoice != null ? invoice.getId() : null)
                .invoiceNumber(invoice != null ? invoice.getInvoiceNumber() : null)
                .otpActive(otpActive)
                .otpExpiresAt(otpExpiresAt)
                .latestLocation(latestLoc)
                .timeline(timeline)
                .build();
    }

    public DeliveryPhase8Dtos.DeliveryLocationDto toLocationDto(DeliveryLocationUpdate u) {
        return DeliveryPhase8Dtos.DeliveryLocationDto.builder()
                .latitude(u.getLatitude())
                .longitude(u.getLongitude())
                .accuracyMeters(u.getAccuracyMeters())
                .recordedAt(u.getRecordedAt())
                .build();
    }
}
