package com.freshbulk.service;

import com.freshbulk.config.DeliveryPhase8Properties;
import com.freshbulk.entity.Delivery;
import com.freshbulk.entity.DeliveryOtp;
import com.freshbulk.entity.DeliveryPartnerProfile;
import com.freshbulk.entity.DeliveryProof;
import com.freshbulk.entity.DeliveryStatusHistory;
import com.freshbulk.entity.Order;
import com.freshbulk.entity.OrderStatusHistory;
import com.freshbulk.entity.User;
import com.freshbulk.enums.AvailabilityStatus;
import com.freshbulk.enums.DeliveryStatus;
import com.freshbulk.enums.EmailType;
import com.freshbulk.enums.NotificationType;
import com.freshbulk.enums.OrderStatus;
import com.freshbulk.enums.PaymentMethod;
import com.freshbulk.enums.PaymentStatus;
import com.freshbulk.enums.SecurityEventStatus;
import com.freshbulk.enums.SecurityEventType;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.ForbiddenActionException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.repository.DeliveryOtpRepository;
import com.freshbulk.repository.DeliveryPartnerProfileRepository;
import com.freshbulk.repository.DeliveryProofRepository;
import com.freshbulk.repository.DeliveryRepository;
import com.freshbulk.repository.DeliveryStatusHistoryRepository;
import com.freshbulk.repository.OrderRepository;
import com.freshbulk.repository.OrderStatusHistoryRepository;
import com.freshbulk.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.Map;

/**
 * Cryptographic Delivery OTP & Proof-of-Delivery service.
 * OTPs are generated via SecureRandom, stored strictly as HMAC-SHA256 hashes,
 * never logged in plaintext, and never exposed to delivery partners.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeliveryOtpService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final DeliveryPhase8Properties deliveryProperties;
    private final DeliveryOtpRepository otpRepository;
    private final DeliveryProofRepository proofRepository;
    private final DeliveryRepository deliveryRepository;
    private final DeliveryPartnerProfileRepository partnerProfileRepository;
    private final DeliveryStatusHistoryRepository deliveryStatusHistoryRepository;
    private final OrderRepository orderRepository;
    private final OrderStatusHistoryRepository orderStatusHistoryRepository;
    private final UserRepository userRepository;
    private final EmailNotificationService emailNotificationService;
    private final NotificationService notificationService;
    private final ErpAuditService erpAuditService;
    private final SecurityAuditService securityAuditService;

    @Value("${app.jwt.secret:freshbulk-delivery-otp-fallback-dev-key}")
    private String fallbackKeySeed;

    public record GeneratedOtpResult(Instant expiresAt, String customerDeliveryOtp) {}

    @Transactional
    public void generateAndDeliverOtpInternal(Delivery delivery, boolean enforceCooldown) {
        if (delivery.getDeliveryStatus() == DeliveryStatus.DELIVERED
                || delivery.getDeliveryStatus() == DeliveryStatus.CANCELLED) {
            throw new BadRequestException("Cannot issue delivery OTP for a completed or cancelled delivery.");
        }
        Instant now = Instant.now();
        if (enforceCooldown) {
            otpRepository.findActiveOtp(delivery.getId()).ifPresent(existing -> {
                long ageSeconds = ChronoUnit.SECONDS.between(existing.getCreatedAt(), now);
                if (ageSeconds < deliveryProperties.getOtpResendCooldownSeconds()) {
                    long wait = deliveryProperties.getOtpResendCooldownSeconds() - ageSeconds;
                    throw new BadRequestException("Please wait " + wait + " seconds before requesting a new delivery OTP.");
                }
            });
        }
        createOtpAndDispatch(delivery);
    }

    @Transactional
    public GeneratedOtpResult requestCustomerDeliveryOtp(Long orderId, Long customerUserId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));
        if (!order.getCustomer().getId().equals(customerUserId)) {
            throw new ForbiddenActionException("You are not authorized to access delivery OTP for this order.");
        }
        Delivery delivery = deliveryRepository.findTopByOrderIdOrderByCreatedAtDesc(orderId)
                .orElseThrow(() -> new BadRequestException("Delivery record has not been dispatched yet for this order."));
        if (delivery.getDeliveryStatus() == DeliveryStatus.DELIVERED || delivery.getDeliveryStatus() == DeliveryStatus.CANCELLED) {
            throw new BadRequestException("Order delivery is already " + delivery.getDeliveryStatus() + ".");
        }

        Instant now = Instant.now();
        otpRepository.findActiveOtp(delivery.getId()).ifPresent(existing -> {
            long ageSeconds = ChronoUnit.SECONDS.between(existing.getCreatedAt(), now);
            if (ageSeconds < deliveryProperties.getOtpResendCooldownSeconds()) {
                long wait = deliveryProperties.getOtpResendCooldownSeconds() - ageSeconds;
                throw new BadRequestException("Please wait " + wait + " seconds before regenerating your delivery OTP.");
            }
        });
        return createOtpAndDispatch(delivery);
    }

    private GeneratedOtpResult createOtpAndDispatch(Delivery delivery) {
        Instant now = Instant.now();
        otpRepository.invalidateActiveOtps(delivery.getId(), now);

        String rawOtp = String.format("%06d", 100000 + SECURE_RANDOM.nextInt(900000));
        Instant expiresAt = now.plus(deliveryProperties.getOtpExpiryMinutes(), ChronoUnit.MINUTES);

        DeliveryOtp otp = new DeliveryOtp();
        otp.setDelivery(delivery);
        otp.setOrder(delivery.getOrder());
        otp.setCustomer(delivery.getOrder().getCustomer());
        otp.setOtpHash(hmacHash(delivery.getId(), rawOtp));
        otp.setAttemptCount(0);
        otp.setMaxAttempts(deliveryProperties.getOtpMaxAttempts());
        otp.setExpiresAt(expiresAt);
        otpRepository.save(otp);

        User customer = delivery.getOrder().getCustomer();
        emailNotificationService.queueErpNotification(
                customer,
                EmailType.DELIVERY_OTP_GENERATED,
                "DEL-OTP-" + otp.getId(),
                "Arun Wholesale Mandi - Delivery Confirmation OTP (" + delivery.getOrder().getOrderNumber() + ")",
                "Share this 6-digit Delivery Confirmation OTP ONLY with your Arun Wholesale Mandi delivery partner at the time of handover: " + rawOtp,
                delivery.getTrackingNumber(),
                "OTP_ACTIVE",
                "Valid until: " + expiresAt + " | Order: " + delivery.getOrder().getOrderNumber(),
                "/orders/" + delivery.getOrder().getOrderNumber() + "/track"
        );
        notificationService.notifyUser(
                customer,
                "Delivery OTP for " + delivery.getOrder().getOrderNumber() + ": " + rawOtp,
                "Share OTP " + rawOtp + " ONLY at physical delivery handover (" + delivery.getTrackingNumber() + ").",
                NotificationType.DELIVERY_UPDATE,
                "DELIVERY",
                delivery.getId()
        );
        return new GeneratedOtpResult(expiresAt, rawOtp);
    }

    @Transactional
    public Delivery verifyOtpAndCompleteDelivery(
            Long deliveryId,
            Long partnerUserId,
            String submittedOtp,
            String recipientName,
            String acknowledgementNote,
            HttpServletRequest httpRequest
    ) {
        Delivery delivery = deliveryRepository.findByIdForUpdate(deliveryId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery not found: " + deliveryId));
        DeliveryPartnerProfile partner = partnerProfileRepository.findByUserId(partnerUserId)
                .orElseThrow(() -> new ForbiddenActionException("Delivery partner profile not found."));
        if (delivery.getDeliveryPartner() == null || !delivery.getDeliveryPartner().getId().equals(partner.getId())) {
            throw new ForbiddenActionException("You are not assigned to this delivery.");
        }
        if (delivery.getDeliveryStatus() == DeliveryStatus.DELIVERED) {
            return delivery;
        }
        if (delivery.getDeliveryStatus() != DeliveryStatus.OUT_FOR_DELIVERY
                && delivery.getDeliveryStatus() != DeliveryStatus.ARRIVED
                && delivery.getDeliveryStatus() != DeliveryStatus.IN_TRANSIT
                && delivery.getDeliveryStatus() != DeliveryStatus.PICKED_UP) {
            throw new BadRequestException("Delivery must be picked up or out for delivery before OTP verification.");
        }

        Order order = delivery.getOrder();
        if (order.getPaymentMethod() == PaymentMethod.CASH_ON_DELIVERY
                && order.getPaymentStatus() != PaymentStatus.PAID
                && delivery.getCodCollectedAmount().compareTo(delivery.getCodExpectedAmount()) < 0) {
            throw new BadRequestException("COD collection must be recorded before completing delivery OTP handover.");
        }

        DeliveryOtp activeOtp = otpRepository.findActiveOtp(delivery.getId())
                .orElseThrow(() -> new BadRequestException("No active delivery OTP exists. Ask customer to regenerate delivery OTP."));

        Instant now = Instant.now();
        if (activeOtp.getExpiresAt().isBefore(now)) {
            activeOtp.setInvalidatedAt(now);
            otpRepository.save(activeOtp);
            throw new BadRequestException("Delivery OTP has expired. Please ask customer to request a fresh OTP.");
        }
        if (activeOtp.getAttemptCount() >= activeOtp.getMaxAttempts()) {
            activeOtp.setInvalidatedAt(now);
            otpRepository.save(activeOtp);
            throw new BadRequestException("Maximum delivery OTP verification attempts exceeded. Contact admin override or resend OTP.");
        }

        String candidateHash = hmacHash(delivery.getId(), submittedOtp.trim());
        boolean match = MessageDigest.isEqual(
                activeOtp.getOtpHash().getBytes(StandardCharsets.UTF_8),
                candidateHash.getBytes(StandardCharsets.UTF_8)
        );
        if (!match) {
            activeOtp.setAttemptCount(activeOtp.getAttemptCount() + 1);
            if (activeOtp.getAttemptCount() >= activeOtp.getMaxAttempts()) {
                activeOtp.setInvalidatedAt(now);
            }
            otpRepository.save(activeOtp);
            throw new BadRequestException("Invalid delivery confirmation OTP.");
        }

        activeOtp.setConsumedAt(now);
        otpRepository.save(activeOtp);

        return finalizeDeliveryCompletion(
                delivery,
                partner.getUser(),
                "DELIVERY_PARTNER",
                "OTP_VERIFIED",
                StringUtils.hasText(recipientName) ? recipientName.trim() : order.getCustomer().getFullName(),
                acknowledgementNote,
                true,
                false,
                null,
                httpRequest
        );
    }

    @Transactional
    public Delivery adminOverrideCompleteDelivery(
            Long deliveryId,
            Long adminUserId,
            String reason,
            String recipientName,
            HttpServletRequest httpRequest
    ) {
        Delivery delivery = deliveryRepository.findByIdForUpdate(deliveryId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery not found: " + deliveryId));
        if (delivery.getDeliveryStatus() == DeliveryStatus.DELIVERED) {
            return delivery;
        }
        User admin = userRepository.findById(adminUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Admin user not found"));
        Instant now = Instant.now();
        otpRepository.invalidateActiveOtps(delivery.getId(), now);

        delivery.setAdminOverrideBy(admin);
        delivery.setAdminOverrideReason(reason.trim());

        Delivery completed = finalizeDeliveryCompletion(
                delivery,
                admin,
                "ADMIN",
                "ADMIN_OVERRIDE",
                StringUtils.hasText(recipientName) ? recipientName.trim() : delivery.getOrder().getCustomer().getFullName(),
                "Admin override completion: " + reason.trim(),
                false,
                true,
                admin,
                httpRequest
        );

        securityAuditService.recordEvent(
                admin,
                SecurityEventType.DELIVERY_OTP_VERIFIED,
                SecurityEventStatus.SUCCESS,
                httpRequest,
                "Admin overrode delivery OTP for " + delivery.getTrackingNumber() + ": " + reason
        );
        return completed;
    }

    private Delivery finalizeDeliveryCompletion(
            Delivery delivery,
            User actor,
            String actorRole,
            String proofType,
            String recipientName,
            String ackNote,
            boolean otpVerified,
            boolean adminOverride,
            User approver,
            HttpServletRequest httpRequest
    ) {
        Instant now = Instant.now();
        DeliveryStatus prevStatus = delivery.getDeliveryStatus();
        delivery.setDeliveryStatus(DeliveryStatus.DELIVERED);
        delivery.setDeliveredAt(now);
        delivery.setRecipientName(recipientName);
        delivery.setProofReference("POD-" + delivery.getTrackingNumber());
        delivery = deliveryRepository.save(delivery);

        DeliveryProof proof = new DeliveryProof();
        proof.setDelivery(delivery);
        proof.setProofType(proofType);
        proof.setRecipientName(recipientName);
        proof.setAcknowledgementNote(StringUtils.hasText(ackNote) ? ackNote.trim() : "Wholesale goods received in good condition.");
        proof.setOtpVerified(otpVerified);
        proof.setAdminOverride(adminOverride);
        proof.setApprovedBy(approver);
        proofRepository.save(proof);

        DeliveryStatusHistory dsh = new DeliveryStatusHistory();
        dsh.setDelivery(delivery);
        dsh.setPreviousStatus(prevStatus);
        dsh.setNewStatus(DeliveryStatus.DELIVERED);
        dsh.setActorUser(actor);
        dsh.setActorRole(actorRole);
        dsh.setRemarks(otpVerified ? "Completed via customer Delivery OTP verification." : "Completed via Admin override.");
        deliveryStatusHistoryRepository.save(dsh);

        Order order = delivery.getOrder();
        OrderStatus prevOrderStatus = order.getOrderStatus();
        if (prevOrderStatus != OrderStatus.DELIVERED) {
            order.setOrderStatus(OrderStatus.DELIVERED);
            order.setDeliveredAt(now);
            orderRepository.save(order);

            OrderStatusHistory osh = new OrderStatusHistory();
            osh.setOrder(order);
            osh.setPreviousStatus(prevOrderStatus);
            osh.setNewStatus(OrderStatus.DELIVERED);
            osh.setChangedBy(actor);
            osh.setActorRole(actorRole);
            osh.setReason("DELIVERED");
            osh.setCustomerVisibleMessage("Your wholesale order has been delivered and confirmed.");
            osh.setInternal(false);
            orderStatusHistoryRepository.save(osh);
        }

        // Release partner back to AVAILABLE if no other active deliveries remain
        if (delivery.getDeliveryPartner() != null) {
            long remainingActive = deliveryRepository.countByDeliveryPartnerIdAndDeliveryStatusIn(
                    delivery.getDeliveryPartner().getId(),
                    java.util.List.of(DeliveryStatus.ASSIGNED, DeliveryStatus.ACCEPTED, DeliveryStatus.READY_FOR_PICKUP,
                            DeliveryStatus.PICKED_UP, DeliveryStatus.IN_TRANSIT, DeliveryStatus.OUT_FOR_DELIVERY, DeliveryStatus.ARRIVED)
            );
            if (remainingActive == 0) {
                delivery.getDeliveryPartner().setAvailabilityStatus(AvailabilityStatus.AVAILABLE);
                partnerProfileRepository.save(delivery.getDeliveryPartner());
            }
        }

        emailNotificationService.queueErpNotification(
                order.getCustomer(),
                EmailType.DELIVERY_COMPLETED,
                "DEL-DONE-" + delivery.getId(),
                "Arun Wholesale Mandi - Order Delivered (" + order.getOrderNumber() + ")",
                "Your wholesale order " + order.getOrderNumber() + " has been delivered to " + recipientName + ".",
                delivery.getTrackingNumber(),
                "DELIVERED",
                "Proof Ref: " + delivery.getProofReference(),
                "/orders/" + order.getId()
        );
        notificationService.notifyUser(
                order.getCustomer(),
                "Order Delivered: " + order.getOrderNumber(),
                "Wholesale shipment " + delivery.getTrackingNumber() + " was delivered cleanly.",
                NotificationType.DELIVERY_UPDATE,
                "ORDER",
                order.getId()
        );
        erpAuditService.record(
                actor != null ? actor.getId() : null,
                actorRole,
                "DELIVERY_COMPLETED",
                "DELIVERY",
                delivery.getId(),
                null,
                Map.of("trackingNumber", delivery.getTrackingNumber(), "otpVerified", otpVerified, "adminOverride", adminOverride),
                "Delivery marked DELIVERED",
                httpRequest
        );
        return delivery;
    }

    private String hmacHash(Long deliveryId, String rawOtp) {
        try {
            String keyStr = StringUtils.hasText(deliveryProperties.getOtpSecret())
                    ? deliveryProperties.getOtpSecret()
                    : fallbackKeySeed;
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(keyStr.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] bytes = mac.doFinal((deliveryId + ":" + rawOtp).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to hash delivery OTP", ex);
        }
    }
}
