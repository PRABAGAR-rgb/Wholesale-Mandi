package com.freshbulk.service;

import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.phase8.DeliveryPhase8Dtos;
import com.freshbulk.entity.Delivery;
import com.freshbulk.entity.DeliveryAssignment;
import com.freshbulk.entity.DeliveryLocationUpdate;
import com.freshbulk.entity.DeliveryPartnerProfile;
import com.freshbulk.entity.DeliverySlot;
import com.freshbulk.entity.DeliveryStatusHistory;
import com.freshbulk.entity.Order;
import com.freshbulk.entity.OrderStatusHistory;
import com.freshbulk.entity.User;
import com.freshbulk.enums.AvailabilityStatus;
import com.freshbulk.enums.DeliveryMethod;
import com.freshbulk.enums.DeliveryStatus;
import com.freshbulk.enums.EmailType;
import com.freshbulk.enums.NotificationType;
import com.freshbulk.enums.OrderStatus;
import com.freshbulk.enums.PaymentMethod;
import com.freshbulk.enums.VerificationStatus;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.ForbiddenActionException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.repository.CodCollectionRepository;
import com.freshbulk.repository.CustomerProfileRepository;
import com.freshbulk.repository.DeliveryAssignmentRepository;
import com.freshbulk.repository.DeliveryLocationUpdateRepository;
import com.freshbulk.repository.DeliveryPartnerProfileRepository;
import com.freshbulk.repository.DeliveryRepository;
import com.freshbulk.repository.DeliverySlotRepository;
import com.freshbulk.repository.DeliveryStatusHistoryRepository;
import com.freshbulk.repository.OrderRepository;
import com.freshbulk.repository.OrderStatusHistoryRepository;
import com.freshbulk.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

/**
 * Wholesale delivery dispatch, partner assignment/reassignment, capacity checks,
 * rescheduling, status synchronization, and logistics SLA KPI reporting.
 */
@Service
@RequiredArgsConstructor
public class DeliveryAssignmentService {

    private static final List<DeliveryStatus> ACTIVE_PARTNER_DELIVERY_STATUSES = List.of(
            DeliveryStatus.ASSIGNED,
            DeliveryStatus.ACCEPTED,
            DeliveryStatus.READY_FOR_PICKUP,
            DeliveryStatus.PICKED_UP,
            DeliveryStatus.IN_TRANSIT,
            DeliveryStatus.OUT_FOR_DELIVERY,
            DeliveryStatus.ARRIVED
    );

    private final DeliveryRepository deliveryRepository;
    private final DeliveryPartnerProfileRepository partnerProfileRepository;
    private final DeliveryAssignmentRepository assignmentRepository;
    private final DeliveryStatusHistoryRepository statusHistoryRepository;
    private final DeliveryLocationUpdateRepository locationRepository;
    private final DeliverySlotRepository slotRepository;
    private final OrderRepository orderRepository;
    private final OrderStatusHistoryRepository orderStatusHistoryRepository;
    private final CustomerProfileRepository customerProfileRepository;
    private final CodCollectionRepository codCollectionRepository;
    private final UserRepository userRepository;
    private final DeliveryOtpService deliveryOtpService;
    private final EmailNotificationService emailNotificationService;
    private final NotificationService notificationService;
    private final ErpAuditService erpAuditService;
    private final DeliveryPartnerKycService kycService;

    @Transactional
    public DeliveryPhase8Dtos.DeliveryDto createOrGetForOrder(Long orderId, Long actorUserId) {
        Delivery delivery = ensureDeliveryForOrderEntity(orderId, actorUserId);
        return toDto(delivery);
    }

    @Transactional
    public Delivery ensureDeliveryForOrderEntity(Long orderId, Long actorUserId) {
        return deliveryRepository.findTopByOrderIdOrderByCreatedAtDesc(orderId).orElseGet(() -> {
            Order order = orderRepository.findById(orderId)
                    .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));
            if (order.getDeliveryMethod() == DeliveryMethod.SELF_PICKUP) {
                throw new BadRequestException("Self-pickup orders do not require partner delivery dispatch.");
            }
            if (order.getOrderStatus() == OrderStatus.CANCELLED || order.getOrderStatus() == OrderStatus.REJECTED || order.getOrderStatus() == OrderStatus.EXPIRED) {
                throw new BadRequestException("Cannot create delivery for order in status " + order.getOrderStatus());
            }

            Delivery d = new Delivery();
            d.setOrder(order);
            d.setDeliveryZone(order.getDeliveryZone());
            d.setDeliverySlot(order.getDeliverySlot());
            d.setDeliveryAddressSnapshot(order.getDeliveryAddressSnapshot());
            d.setTrackingNumber("AWM-TRK-" + order.getOrderNumber());
            d.setDeliveryStatus(DeliveryStatus.PENDING_ASSIGNMENT);
            d.setTotalPackageWeightKg(order.getTotalWeightKg() != null ? order.getTotalWeightKg() : BigDecimal.ZERO);
            d.setDeliveryCharge(order.getDeliveryCharge() != null ? order.getDeliveryCharge() : BigDecimal.ZERO);
            d.setCodExpectedAmount(order.getPaymentMethod() == PaymentMethod.CASH_ON_DELIVERY
                    ? order.getTotalAmount() : BigDecimal.ZERO);
            if (order.getScheduledDeliveryDate() != null) {
                d.setScheduledAt(order.getScheduledDeliveryDate().atTime(8, 0).atZone(ZoneId.of("Asia/Kolkata")).toInstant());
                d.setEstimatedDeliveryTime(order.getScheduledDeliveryDate().atTime(12, 0).atZone(ZoneId.of("Asia/Kolkata")).toInstant());
            }
            d = deliveryRepository.save(d);

            recordDeliveryHistory(d, null, DeliveryStatus.PENDING_ASSIGNMENT, actorUserId, "SYSTEM",
                    "Delivery dispatch record initialized for order " + order.getOrderNumber());
            return d;
        });
    }

    @Transactional
    public DeliveryPhase8Dtos.DeliveryDto assignPartner(
            Long deliveryId,
            DeliveryPhase8Dtos.AssignDeliveryRequest req,
            Long actorUserId,
            HttpServletRequest httpRequest
    ) {
        Delivery delivery = deliveryRepository.findByIdForUpdate(deliveryId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery not found: " + deliveryId));
        if (delivery.getDeliveryStatus() == DeliveryStatus.DELIVERED || delivery.getDeliveryStatus() == DeliveryStatus.CANCELLED) {
            throw new BadRequestException("Cannot assign a partner to a " + delivery.getDeliveryStatus() + " delivery.");
        }

        DeliveryPartnerProfile partner = partnerProfileRepository.findById(req.getDeliveryPartnerId())
                .orElseThrow(() -> new ResourceNotFoundException("Delivery partner not found: " + req.getDeliveryPartnerId()));
        if (partner.getVerificationStatus() != VerificationStatus.APPROVED || !partner.isActive()) {
            throw new BadRequestException("Selected delivery partner must be APPROVED and active before assignment.");
        }
        kycService.enforceAssignmentEligibility(partner);
        if (delivery.getTotalPackageWeightKg() != null
                && partner.getMaxCapacityKg() != null
                && delivery.getTotalPackageWeightKg().compareTo(partner.getMaxCapacityKg()) > 0) {
            throw new BadRequestException("Order weight (" + delivery.getTotalPackageWeightKg() + " kg) exceeds partner capacity ("
                    + partner.getMaxCapacityKg() + " kg).");
        }

        DeliveryPartnerProfile prevPartner = delivery.getDeliveryPartner();
        DeliveryStatus prevStatus = delivery.getDeliveryStatus();
        String actionType = prevPartner != null ? "REASSIGNED" : "ASSIGNED";

        delivery.setDeliveryPartner(partner);
        delivery.setAssignedAt(Instant.now());
        if (req.getEstimatedDeliveryTime() != null) {
            delivery.setEstimatedDeliveryTime(req.getEstimatedDeliveryTime());
        }
        delivery.setDeliveryStatus(DeliveryStatus.ASSIGNED);
        delivery = deliveryRepository.save(delivery);

        partner.setAvailabilityStatus(AvailabilityStatus.ON_DELIVERY);
        partnerProfileRepository.save(partner);

        User actor = userRepository.findById(actorUserId).orElse(null);
        DeliveryAssignment assignment = new DeliveryAssignment();
        assignment.setDelivery(delivery);
        assignment.setDeliveryPartner(partner);
        assignment.setPreviousPartner(prevPartner);
        assignment.setActionType(actionType);
        assignment.setActorUser(actor);
        assignment.setReason(StringUtils.hasText(req.getReason()) ? req.getReason().trim() : actionType + " by Admin");
        assignmentRepository.save(assignment);

        recordDeliveryHistory(delivery, prevStatus, DeliveryStatus.ASSIGNED, actorUserId, "ADMIN",
                actionType + " to " + partner.getUser().getFullName() + " (" + partner.getVehicleNumber() + ")");

        emailNotificationService.queueErpNotification(
                partner.getUser(),
                EmailType.DELIVERY_ASSIGNED,
                "DEL-ASN-" + delivery.getId() + "-" + partner.getId(),
                "Arun Wholesale Mandi - New Delivery Assigned (" + delivery.getTrackingNumber() + ")",
                "You have been assigned wholesale delivery " + delivery.getTrackingNumber() + " for order " + delivery.getOrder().getOrderNumber() + ".",
                delivery.getTrackingNumber(),
                "ASSIGNED",
                "Expected Weight: " + delivery.getTotalPackageWeightKg() + " kg | COD Expected: INR " + delivery.getCodExpectedAmount(),
                "/delivery/assignments/" + delivery.getId()
        );
        notificationService.notifyUser(
                partner.getUser(),
                "New Delivery Assigned: " + delivery.getOrder().getOrderNumber(),
                "Tracking " + delivery.getTrackingNumber() + " assigned to you.",
                NotificationType.DELIVERY_UPDATE,
                "DELIVERY",
                delivery.getId()
        );
        notificationService.notifyUser(
                delivery.getOrder().getCustomer(),
                "Delivery Partner Assigned: " + delivery.getOrder().getOrderNumber(),
                partner.getUser().getFullName() + " (" + partner.getVehicleType() + ") has been assigned to your order.",
                NotificationType.DELIVERY_UPDATE,
                "ORDER",
                delivery.getOrder().getId()
        );
        erpAuditService.record(
                actorUserId,
                "ADMIN",
                "DELIVERY_" + actionType,
                "DELIVERY",
                delivery.getId(),
                null,
                Map.of("trackingNumber", delivery.getTrackingNumber(), "partnerId", partner.getId()),
                assignment.getReason(),
                httpRequest
        );
        return toDto(delivery);
    }

    @Transactional
    public DeliveryPhase8Dtos.DeliveryDto rescheduleDelivery(
            Long deliveryId,
            DeliveryPhase8Dtos.RescheduleDeliveryRequest req,
            Long actorUserId,
            HttpServletRequest httpRequest
    ) {
        Delivery delivery = deliveryRepository.findByIdForUpdate(deliveryId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery not found: " + deliveryId));
        if (delivery.getDeliveryStatus() == DeliveryStatus.DELIVERED || delivery.getDeliveryStatus() == DeliveryStatus.CANCELLED) {
            throw new BadRequestException("Cannot reschedule a delivered or cancelled shipment.");
        }
        DeliveryStatus prev = delivery.getDeliveryStatus();
        delivery.setScheduledAt(req.getScheduledAt());
        delivery.setEstimatedDeliveryTime(req.getScheduledAt());
        if (req.getDeliverySlotId() != null) {
            DeliverySlot slot = slotRepository.findById(req.getDeliverySlotId())
                    .orElseThrow(() -> new ResourceNotFoundException("Delivery slot not found"));
            delivery.setDeliverySlot(slot);
        }
        delivery.setDeliveryStatus(DeliveryStatus.RESCHEDULED);
        delivery = deliveryRepository.save(delivery);

        recordDeliveryHistory(delivery, prev, DeliveryStatus.RESCHEDULED, actorUserId, "ADMIN", req.getReason().trim());
        emailNotificationService.queueErpNotification(
                delivery.getOrder().getCustomer(),
                EmailType.DELIVERY_RESCHEDULED,
                "DEL-RSCH-" + delivery.getId() + "-" + System.currentTimeMillis(),
                "Arun Wholesale Mandi - Delivery Rescheduled (" + delivery.getOrder().getOrderNumber() + ")",
                "Your delivery " + delivery.getTrackingNumber() + " has been rescheduled to " + req.getScheduledAt() + ".",
                delivery.getTrackingNumber(),
                "RESCHEDULED",
                "Reason: " + req.getReason(),
                "/orders/" + delivery.getOrder().getOrderNumber() + "/track"
        );
        erpAuditService.record(
                actorUserId,
                "ADMIN",
                "DELIVERY_RESCHEDULED",
                "DELIVERY",
                delivery.getId(),
                null,
                Map.of("scheduledAt", req.getScheduledAt().toString(), "reason", req.getReason()),
                req.getReason(),
                httpRequest
        );
        return toDto(delivery);
    }

    @Transactional
    public DeliveryPhase8Dtos.DeliveryDto updatePartnerDeliveryStatus(
            Long deliveryId,
            Long partnerUserId,
            DeliveryPhase8Dtos.UpdateDeliveryStatusRequest req,
            HttpServletRequest httpRequest
    ) {
        Delivery delivery = deliveryRepository.findByIdForUpdate(deliveryId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery not found: " + deliveryId));
        DeliveryPartnerProfile partner = partnerProfileRepository.findByUserId(partnerUserId)
                .orElseThrow(() -> new ForbiddenActionException("Delivery partner profile not found."));
        if (delivery.getDeliveryPartner() == null || !delivery.getDeliveryPartner().getId().equals(partner.getId())) {
            throw new ForbiddenActionException("You are not assigned to this delivery.");
        }

        DeliveryStatus target = req.getTargetStatus();
        if (target == DeliveryStatus.DELIVERED) {
            throw new BadRequestException("Use Delivery OTP verification or Admin Override to mark a delivery as DELIVERED.");
        }
        DeliveryStatus prev = delivery.getDeliveryStatus();
        Instant now = Instant.now();
        Order order = delivery.getOrder();

        switch (target) {
            case ACCEPTED -> {
                delivery.setAcceptedAt(now);
                emailNotificationService.queueErpNotification(
                        order.getCustomer(), EmailType.DELIVERY_ACCEPTED, "DEL-ACC-" + delivery.getId(),
                        "Arun Wholesale Mandi - Delivery Accepted (" + order.getOrderNumber() + ")",
                        "Your delivery partner " + partner.getUser().getFullName() + " has accepted shipment " + delivery.getTrackingNumber() + ".",
                        delivery.getTrackingNumber(), "ACCEPTED", "", "/orders/" + order.getOrderNumber() + "/track"
                );
            }
            case READY_FOR_PICKUP -> {}
            case PICKED_UP -> {
                delivery.setPickedUpAt(now);
                syncOrderStatus(order, OrderStatus.DISPATCHED, partner.getUser(), "DELIVERY_PARTNER",
                        "Order picked up from mandi warehouse by " + partner.getUser().getFullName());
                emailNotificationService.queueErpNotification(
                        order.getCustomer(), EmailType.ORDER_PICKED_UP, "DEL-PKU-" + delivery.getId(),
                        "Arun Wholesale Mandi - Order Picked Up (" + order.getOrderNumber() + ")",
                        "Your wholesale produce has been picked up for transit.",
                        delivery.getTrackingNumber(), "PICKED_UP", "", "/orders/" + order.getOrderNumber() + "/track"
                );
            }
            case IN_TRANSIT -> {
                syncOrderStatus(order, OrderStatus.DISPATCHED, partner.getUser(), "DELIVERY_PARTNER",
                        "Wholesale delivery is in transit.");
            }
            case OUT_FOR_DELIVERY -> {
                delivery.setOutForDeliveryAt(now);
                delivery.setDeliveryAttempts(delivery.getDeliveryAttempts() + 1);
                syncOrderStatus(order, OrderStatus.OUT_FOR_DELIVERY, partner.getUser(), "DELIVERY_PARTNER",
                        "Your order is out for delivery.");
                emailNotificationService.queueErpNotification(
                        order.getCustomer(), EmailType.ORDER_OUT_FOR_DELIVERY, "DEL-OFD-" + delivery.getId() + "-" + delivery.getDeliveryAttempts(),
                        "Arun Wholesale Mandi - Out for Delivery (" + order.getOrderNumber() + ")",
                        "Your order is out for delivery with " + partner.getUser().getFullName() + ".",
                        delivery.getTrackingNumber(), "OUT_FOR_DELIVERY", "", "/orders/" + order.getOrderNumber() + "/track"
                );
                // Generate fresh customer Delivery OTP cleanly without exposing it to the partner
                deliveryOtpService.generateAndDeliverOtpInternal(delivery, false);
            }
            case ARRIVED -> delivery.setArrivedAt(now);
            case FAILED, DELIVERY_FAILED, RETURN_TO_WAREHOUSE -> {
                delivery.setFailureCategory(req.getFailureCategory());
                delivery.setFailedReason(StringUtils.hasText(req.getRemarks()) ? req.getRemarks().trim() : "Delivery attempt unsuccessful.");
                emailNotificationService.queueErpNotification(
                        order.getCustomer(), EmailType.DELIVERY_FAILED, "DEL-FAIL-" + delivery.getId() + "-" + System.currentTimeMillis(),
                        "Arun Wholesale Mandi - Delivery Attempt Failed (" + order.getOrderNumber() + ")",
                        "Delivery attempt for order " + order.getOrderNumber() + " could not be completed.",
                        delivery.getTrackingNumber(), target.name(), delivery.getFailedReason(), "/orders/" + order.getOrderNumber() + "/track"
                );
                notificationService.notifyAdmins(
                        "Delivery Failed: " + delivery.getTrackingNumber(),
                        delivery.getFailedReason(),
                        NotificationType.DELIVERY_UPDATE,
                        "DELIVERY",
                        delivery.getId()
                );
            }
            default -> throw new BadRequestException("Unsupported delivery partner status transition: " + target);
        }

        delivery.setDeliveryStatus(target);
        delivery = deliveryRepository.save(delivery);
        recordDeliveryHistory(delivery, prev, target, partnerUserId, "DELIVERY_PARTNER",
                StringUtils.hasText(req.getRemarks()) ? req.getRemarks().trim() : "Status updated to " + target.name());

        erpAuditService.record(
                partnerUserId,
                "DELIVERY_PARTNER",
                "DELIVERY_STATUS_UPDATED",
                "DELIVERY",
                delivery.getId(),
                null,
                Map.of("previousStatus", prev.name(), "newStatus", target.name()),
                req.getRemarks(),
                httpRequest
        );
        return toDto(delivery);
    }

    @Transactional(readOnly = true)
    public PagedResponse<DeliveryPhase8Dtos.DeliveryDto> searchAdminDeliveries(
            DeliveryStatus status,
            Long partnerId,
            boolean unassignedOnly,
            String search,
            int page,
            int size
    ) {
        Page<Delivery> p = deliveryRepository.searchDeliveries(
                status,
                partnerId,
                unassignedOnly,
                StringUtils.hasText(search) ? search.trim() : null,
                PageRequest.of(page, size)
        );
        return PagedResponse.from(p.map(this::toDto));
    }

    @Transactional(readOnly = true)
    public PagedResponse<DeliveryPhase8Dtos.DeliveryDto> listPartnerDeliveries(Long partnerUserId, int page, int size) {
        DeliveryPartnerProfile partner = partnerProfileRepository.findByUserId(partnerUserId)
                .orElseThrow(() -> new ForbiddenActionException("Delivery partner profile not found."));
        return PagedResponse.from(
                deliveryRepository.findByDeliveryPartnerIdOrderByCreatedAtDesc(partner.getId(), PageRequest.of(page, size))
                        .map(this::toDto)
        );
    }

    @Transactional(readOnly = true)
    public DeliveryPhase8Dtos.DeliveryDto getDeliveryDetails(Long deliveryId, Long requesterId, boolean isAdmin) {
        Delivery d = deliveryRepository.findById(deliveryId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery not found: " + deliveryId));
        if (!isAdmin) {
            DeliveryPartnerProfile partner = partnerProfileRepository.findByUserId(requesterId)
                    .orElseThrow(() -> new ForbiddenActionException("Partner profile required."));
            if (d.getDeliveryPartner() == null || !d.getDeliveryPartner().getId().equals(partner.getId())) {
                throw new ForbiddenActionException("You are not authorized to view this delivery.");
            }
        }
        return toDto(d);
    }

    @Transactional(readOnly = true)
    public PagedResponse<DeliveryPhase8Dtos.DeliveryPartnerSummaryDto> listPartners(VerificationStatus status, int page, int size) {
        Page<DeliveryPartnerProfile> p = status != null
                ? partnerProfileRepository.findByVerificationStatus(status, PageRequest.of(page, size))
                : partnerProfileRepository.findAll(PageRequest.of(page, size));
        return PagedResponse.from(p.map(this::toPartnerSummary));
    }

    @Transactional(readOnly = true)
    public List<DeliveryPhase8Dtos.DeliveryPartnerSummaryDto> listAvailableApprovedPartners() {
        return partnerProfileRepository.findAll().stream()
                .filter(p -> p.getVerificationStatus() == VerificationStatus.APPROVED && p.isActive())
                .map(this::toPartnerSummary)
                .toList();
    }

    @Transactional
    public DeliveryPhase8Dtos.DeliveryPartnerSummaryDto updatePartnerProfile(
            Long partnerProfileIdOrNull,
            Long actorUserId,
            boolean isAdmin,
            DeliveryPhase8Dtos.UpdatePartnerOperationalRequest req
    ) {
        DeliveryPartnerProfile p = isAdmin && partnerProfileIdOrNull != null
                ? partnerProfileRepository.findById(partnerProfileIdOrNull)
                    .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + partnerProfileIdOrNull))
                : partnerProfileRepository.findByUserId(actorUserId)
                    .orElseThrow(() -> new ForbiddenActionException("Partner profile not found."));
        if (req.getAvailabilityStatus() != null) p.setAvailabilityStatus(req.getAvailabilityStatus());
        if (StringUtils.hasText(req.getServiceArea())) p.setServiceArea(req.getServiceArea().trim());
        if (req.getMaxCapacityKg() != null) p.setMaxCapacityKg(req.getMaxCapacityKg());
        if (req.getActive() != null && isAdmin) p.setActive(req.getActive());
        if (StringUtils.hasText(req.getVehicleType())) p.setVehicleType(req.getVehicleType().trim());
        if (StringUtils.hasText(req.getVehicleNumber())) p.setVehicleNumber(req.getVehicleNumber().trim().toUpperCase());
        return toPartnerSummary(partnerProfileRepository.save(p));
    }

    @Transactional(readOnly = true)
    public DeliveryPhase8Dtos.DeliveryPartnerSummaryDto getMyPartnerProfile(Long partnerUserId) {
        DeliveryPartnerProfile p = partnerProfileRepository.findByUserId(partnerUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery partner profile not found"));
        return toPartnerSummary(p);
    }

    @Transactional(readOnly = true)
    public DeliveryPhase8Dtos.DeliveryDashboardReportDto getDeliveryDashboardReport() {
        List<Delivery> all = deliveryRepository.findAll();
        long unassigned = all.stream().filter(d -> d.getDeliveryPartner() == null && d.getDeliveryStatus() == DeliveryStatus.PENDING_ASSIGNMENT).count();
        long active = all.stream().filter(d -> ACTIVE_PARTNER_DELIVERY_STATUSES.contains(d.getDeliveryStatus())).count();
        long completed = all.stream().filter(d -> d.getDeliveryStatus() == DeliveryStatus.DELIVERED).count();
        long failed = all.stream().filter(d -> d.getDeliveryStatus() == DeliveryStatus.FAILED || d.getDeliveryStatus() == DeliveryStatus.DELIVERY_FAILED).count();
        long availPartners = partnerProfileRepository.countByAvailabilityStatusAndVerificationStatusAndActiveTrue(
                AvailabilityStatus.AVAILABLE, VerificationStatus.APPROVED);

        Instant startOfDay = LocalDate.now(ZoneId.of("Asia/Kolkata")).atStartOfDay(ZoneId.of("Asia/Kolkata")).toInstant();
        BigDecimal todaysCod = all.stream()
                .filter(d -> d.getCodCollectedAt() != null && !d.getCodCollectedAt().isBefore(startOfDay))
                .map(Delivery::getCodCollectedAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal unsettledCod = codCollectionRepository.findUnsettledCollections(null).stream()
                .map(c -> c.getCollectedAmount() != null ? c.getCollectedAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<Delivery> delivered = all.stream()
                .filter(d -> d.getDeliveryStatus() == DeliveryStatus.DELIVERED && d.getDeliveredAt() != null && d.getAssignedAt() != null)
                .toList();
        BigDecimal avgMins = BigDecimal.ZERO;
        BigDecimal onTimePct = BigDecimal.ZERO;
        if (!delivered.isEmpty()) {
            long totalMins = delivered.stream().mapToLong(d -> Math.max(0L, Duration.between(d.getAssignedAt(), d.getDeliveredAt()).toMinutes())).sum();
            avgMins = BigDecimal.valueOf(totalMins).divide(BigDecimal.valueOf(delivered.size()), 1, RoundingMode.HALF_UP);
            long onTimeCount = delivered.stream()
                    .filter(d -> d.getEstimatedDeliveryTime() == null || !d.getDeliveredAt().isAfter(d.getEstimatedDeliveryTime()))
                    .count();
            onTimePct = BigDecimal.valueOf(onTimeCount * 100.0 / delivered.size()).setScale(1, RoundingMode.HALF_UP);
        }

        return DeliveryPhase8Dtos.DeliveryDashboardReportDto.builder()
                .unassignedDeliveries(unassigned)
                .activeDeliveries(active)
                .completedDeliveries(completed)
                .failedDeliveries(failed)
                .availablePartners(availPartners)
                .todaysCodCollected(todaysCod)
                .outstandingCodSettlements(unsettledCod)
                .averageDeliveryMinutes(avgMins)
                .onTimeDeliveryPercentage(onTimePct)
                .build();
    }

    private void syncOrderStatus(Order order, OrderStatus target, User actor, String actorRole, String msg) {
        OrderStatus prev = order.getOrderStatus();
        if (prev == target || prev == OrderStatus.DELIVERED || prev == OrderStatus.CANCELLED) {
            return;
        }
        order.setOrderStatus(target);
        if (target == OrderStatus.DISPATCHED && order.getDispatchedAt() == null) {
            order.setDispatchedAt(Instant.now());
        }
        orderRepository.save(order);

        OrderStatusHistory osh = new OrderStatusHistory();
        osh.setOrder(order);
        osh.setPreviousStatus(prev);
        osh.setNewStatus(target);
        osh.setChangedBy(actor);
        osh.setActorRole(actorRole);
        osh.setReason("DELIVERY_" + target.name());
        osh.setCustomerVisibleMessage(msg);
        osh.setInternal(false);
        orderStatusHistoryRepository.save(osh);
    }

    private void recordDeliveryHistory(Delivery d, DeliveryStatus prev, DeliveryStatus next, Long actorId, String role, String remarks) {
        DeliveryStatusHistory h = new DeliveryStatusHistory();
        h.setDelivery(d);
        h.setPreviousStatus(prev);
        h.setNewStatus(next);
        h.setActorUser(actorId != null ? userRepository.findById(actorId).orElse(null) : null);
        h.setActorRole(role);
        h.setRemarks(remarks != null && remarks.length() > 490 ? remarks.substring(0, 490) : remarks);
        statusHistoryRepository.save(h);
    }

    public DeliveryPhase8Dtos.DeliveryDto toDto(Delivery d) {
        var cp = customerProfileRepository.findByUserId(d.getOrder().getCustomer().getId()).orElse(null);
        DeliveryLocationUpdate latestLoc = locationRepository.findTopByDeliveryIdOrderByRecordedAtDesc(d.getId()).orElse(null);
        List<DeliveryPhase8Dtos.DeliveryStatusHistoryDto> hist = statusHistoryRepository.findByDeliveryIdOrderByCreatedAtAsc(d.getId())
                .stream()
                .map(h -> DeliveryPhase8Dtos.DeliveryStatusHistoryDto.builder()
                        .previousStatus(h.getPreviousStatus())
                        .newStatus(h.getNewStatus())
                        .actorRole(h.getActorRole())
                        .remarks(h.getRemarks())
                        .createdAt(h.getCreatedAt())
                        .build())
                .toList();

        return DeliveryPhase8Dtos.DeliveryDto.builder()
                .id(d.getId())
                .trackingNumber(d.getTrackingNumber())
                .orderId(d.getOrder().getId())
                .orderNumber(d.getOrder().getOrderNumber())
                .orderStatus(d.getOrder().getOrderStatus().name())
                .paymentMethod(d.getOrder().getPaymentMethod() != null ? d.getOrder().getPaymentMethod().name() : null)
                .paymentStatus(d.getOrder().getPaymentStatus() != null ? d.getOrder().getPaymentStatus().name() : null)
                .customerId(d.getOrder().getCustomer().getId())
                .customerName(d.getOrder().getCustomer().getFullName())
                .customerPhone(d.getOrder().getCustomer().getPhoneNumber())
                .customerBusinessName(cp != null ? cp.getBusinessName() : null)
                .deliveryPartnerId(d.getDeliveryPartner() != null ? d.getDeliveryPartner().getId() : null)
                .deliveryPartnerName(d.getDeliveryPartner() != null ? d.getDeliveryPartner().getUser().getFullName() : null)
                .deliveryPartnerPhone(d.getDeliveryPartner() != null ? d.getDeliveryPartner().getUser().getPhoneNumber() : null)
                .vehicleInfo(d.getDeliveryPartner() != null
                        ? d.getDeliveryPartner().getVehicleType() + " (" + d.getDeliveryPartner().getVehicleNumber() + ")"
                        : null)
                .deliveryZoneName(d.getDeliveryZone() != null ? d.getDeliveryZone().getZoneName() : null)
                .deliverySlotLabel(d.getDeliverySlot() != null ? d.getDeliverySlot().getLabel() : d.getOrder().getScheduledSlotLabel())
                .deliveryAddressSnapshot(d.getDeliveryAddressSnapshot())
                .deliveryStatus(d.getDeliveryStatus())
                .scheduledAt(d.getScheduledAt())
                .estimatedDeliveryTime(d.getEstimatedDeliveryTime())
                .assignedAt(d.getAssignedAt())
                .acceptedAt(d.getAcceptedAt())
                .pickedUpAt(d.getPickedUpAt())
                .outFordeliveryAt(d.getOutForDeliveryAt())
                .arrivedAt(d.getArrivedAt())
                .deliveredAt(d.getDeliveredAt())
                .failedReason(d.getFailedReason())
                .failureCategory(d.getFailureCategory())
                .deliveryAttempts(d.getDeliveryAttempts())
                .totalPackageWeightKg(d.getTotalPackageWeightKg())
                .deliveryCharge(d.getDeliveryCharge())
                .codExpectedAmount(d.getCodExpectedAmount())
                .codCollectedAmount(d.getCodCollectedAmount())
                .codCollectedAt(d.getCodCollectedAt())
                .recipientName(d.getRecipientName())
                .proofReference(d.getProofReference())
                .latestLocation(latestLoc != null ? DeliveryPhase8Dtos.DeliveryLocationDto.builder()
                        .latitude(latestLoc.getLatitude())
                        .longitude(latestLoc.getLongitude())
                        .accuracyMeters(latestLoc.getAccuracyMeters())
                        .recordedAt(latestLoc.getRecordedAt())
                        .build() : null)
                .statusHistory(hist)
                .build();
    }

    private DeliveryPhase8Dtos.DeliveryPartnerSummaryDto toPartnerSummary(DeliveryPartnerProfile p) {
        long activeCount = deliveryRepository.countByDeliveryPartnerIdAndDeliveryStatusIn(p.getId(), ACTIVE_PARTNER_DELIVERY_STATUSES);
        long completedCount = deliveryRepository.countByDeliveryPartnerIdAndDeliveryStatusIn(p.getId(), List.of(DeliveryStatus.DELIVERED));
        BigDecimal unsettledCod = codCollectionRepository.sumUnsettledAmountByPartner(p.getId());
        return DeliveryPhase8Dtos.DeliveryPartnerSummaryDto.builder()
                .profileId(p.getId())
                .userId(p.getUser().getId())
                .fullName(p.getUser().getFullName())
                .email(p.getUser().getEmail())
                .phoneNumber(p.getUser().getPhoneNumber())
                .profileImageUrl(p.getUser().getProfileImageUrl())
                .vehicleType(p.getVehicleType())
                .vehicleNumber(p.getVehicleNumber())
                .serviceArea(p.getServiceArea())
                .maxCapacityKg(p.getMaxCapacityKg())
                .availabilityStatus(p.getAvailabilityStatus())
                .verificationStatus(p.getVerificationStatus())
                .active(p.isActive())
                .activeDeliveriesCount(activeCount)
                .completedDeliveriesCount(completedCount)
                .unsettledCodAmount(unsettledCod != null ? unsettledCod : BigDecimal.ZERO)
                .build();
    }
}
