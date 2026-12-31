package com.freshbulk.service;

import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.phase8.DeliveryPhase8Dtos;
import com.freshbulk.entity.CodCollection;
import com.freshbulk.entity.CodSettlement;
import com.freshbulk.entity.CodSettlementAllocation;
import com.freshbulk.entity.Delivery;
import com.freshbulk.entity.DeliveryPartnerProfile;
import com.freshbulk.entity.Order;
import com.freshbulk.entity.Payment;
import com.freshbulk.entity.User;
import com.freshbulk.enums.CodSettlementStatus;
import com.freshbulk.enums.EmailType;
import com.freshbulk.enums.NotificationType;
import com.freshbulk.enums.PaymentMethod;
import com.freshbulk.enums.PaymentStatus;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.DuplicateResourceException;
import com.freshbulk.exception.ForbiddenActionException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.repository.CodCollectionRepository;
import com.freshbulk.repository.CodSettlementAllocationRepository;
import com.freshbulk.repository.CodSettlementRepository;
import com.freshbulk.repository.DeliveryPartnerProfileRepository;
import com.freshbulk.repository.DeliveryRepository;
import com.freshbulk.repository.OrderRepository;
import com.freshbulk.repository.PaymentRepository;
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
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * COD collection recording by delivery partners and verified batch settlement reconciliation.
 * Ensures COD settlement never creates duplicate customer order revenue entries.
 */
@Service
@RequiredArgsConstructor
public class CodSettlementService {

    private final CodCollectionRepository collectionRepository;
    private final CodSettlementRepository settlementRepository;
    private final CodSettlementAllocationRepository allocationRepository;
    private final DeliveryRepository deliveryRepository;
    private final DeliveryPartnerProfileRepository partnerProfileRepository;
    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final UserRepository userRepository;
    private final ErpNumberService erpNumberService;
    private final EmailNotificationService emailNotificationService;
    private final NotificationService notificationService;
    private final ErpAuditService erpAuditService;

    @Transactional
    public DeliveryPhase8Dtos.CodCollectionDto recordCodCollection(
            Long deliveryId,
            Long partnerUserId,
            DeliveryPhase8Dtos.RecordCodCollectionRequest req,
            HttpServletRequest httpRequest
    ) {
        Delivery delivery = deliveryRepository.findByIdForUpdate(deliveryId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery not found: " + deliveryId));
        DeliveryPartnerProfile partner = partnerProfileRepository.findByUserId(partnerUserId)
                .orElseThrow(() -> new ForbiddenActionException("Delivery partner profile not found."));
        if (delivery.getDeliveryPartner() == null || !delivery.getDeliveryPartner().getId().equals(partner.getId())) {
            throw new ForbiddenActionException("You are not assigned to this delivery.");
        }

        Order order = delivery.getOrder();
        if (order.getPaymentMethod() != PaymentMethod.CASH_ON_DELIVERY) {
            throw new BadRequestException("Order " + order.getOrderNumber() + " is not a Cash on Delivery order.");
        }
        if (collectionRepository.existsByDeliveryId(deliveryId)) {
            throw new DuplicateResourceException("COD collection has already been recorded for delivery " + delivery.getTrackingNumber());
        }

        BigDecimal collected = req.getCollectedAmount().setScale(2, RoundingMode.HALF_UP);
        BigDecimal expected = delivery.getCodExpectedAmount().compareTo(BigDecimal.ZERO) > 0
                ? delivery.getCodExpectedAmount() : order.getTotalAmount();
        if (collected.compareTo(expected) != 0) {
            throw new BadRequestException("Collected COD amount INR " + collected + " must match expected INR " + expected + ".");
        }

        Instant now = Instant.now();
        CodCollection col = new CodCollection();
        col.setDelivery(delivery);
        col.setOrder(order);
        col.setDeliveryPartner(partner);
        col.setExpectedAmount(expected);
        col.setCollectedAmount(collected);
        col.setCollectionMethod(StringUtils.hasText(req.getCollectionMethod()) ? req.getCollectionMethod().trim().toUpperCase() : "CASH");
        col.setCollectedAt(now);
        col.setVerificationStatus("COLLECTED");
        col.setRemarks(StringUtils.hasText(req.getRemarks()) ? req.getRemarks().trim() : null);
        col = collectionRepository.save(col);

        delivery.setCodCollectedAmount(collected);
        delivery.setCodCollectedAt(now);
        deliveryRepository.save(delivery);

        // Update Payment & Order payment status cleanly without adding duplicate ledger entries
        order.setPaymentStatus(PaymentStatus.PAID);
        orderRepository.save(order);
        paymentRepository.findByOrderIdOrderByCreatedAtDesc(order.getId()).stream()
                .filter(p -> p.getPaymentMethod() == PaymentMethod.CASH_ON_DELIVERY)
                .findFirst()
                .ifPresent(p -> {
                    p.setPaymentStatus(PaymentStatus.PAID);
                    p.setCapturedAmount(collected);
                    p.setCollectedAt(now);
                    p.setPaidAt(now);
                    p.setCollectedBy(partner.getUser());
                    paymentRepository.save(p);
                });

        emailNotificationService.queueErpNotification(
                order.getCustomer(),
                EmailType.COD_PAYMENT_RECEIVED,
                "COD-RCV-" + col.getId(),
                "Arun Wholesale Mandi - COD Payment Received (" + order.getOrderNumber() + ")",
                "Cash on Delivery payment of INR " + collected + " was received by delivery partner " + partner.getUser().getFullName() + ".",
                delivery.getTrackingNumber(),
                "PAID",
                "Collection Method: " + col.getCollectionMethod(),
                "/customer/orders/" + order.getId()
        );
        notificationService.notifyAdmins(
                "COD Collected: " + order.getOrderNumber(),
                partner.getUser().getFullName() + " collected INR " + collected + " COD for order " + order.getOrderNumber(),
                NotificationType.PAYMENT_UPDATE,
                "COD_COLLECTION",
                col.getId()
        );
        erpAuditService.record(
                partnerUserId,
                "DELIVERY_PARTNER",
                "COD_COLLECTED",
                "COD_COLLECTION",
                col.getId(),
                null,
                Map.of("deliveryId", deliveryId, "amount", collected, "orderNumber", order.getOrderNumber()),
                "Recorded COD collection",
                httpRequest
        );
        return toCollectionDto(col, false);
    }

    @Transactional(readOnly = true)
    public PagedResponse<DeliveryPhase8Dtos.CodCollectionDto> listPartnerCollections(Long partnerUserId, int page, int size) {
        DeliveryPartnerProfile partner = partnerProfileRepository.findByUserId(partnerUserId)
                .orElseThrow(() -> new ForbiddenActionException("Delivery partner profile not found."));
        Set<Long> settledIds = findSettledCollectionIds();
        Page<CodCollection> p = collectionRepository.findByDeliveryPartnerIdOrderByCollectedAtDesc(partner.getId(), PageRequest.of(page, size));
        return PagedResponse.from(p.map(c -> toCollectionDto(c, settledIds.contains(c.getId()))));
    }

    @Transactional(readOnly = true)
    public List<DeliveryPhase8Dtos.CodCollectionDto> listUnsettledCollections(Long partnerId) {
        return collectionRepository.findUnsettledCollections(partnerId).stream()
                .map(c -> toCollectionDto(c, false))
                .toList();
    }

    @Transactional
    public DeliveryPhase8Dtos.CodSettlementDto createSettlement(
            DeliveryPhase8Dtos.CreateCodSettlementRequest req,
            Long actorUserId,
            HttpServletRequest httpRequest
    ) {
        DeliveryPartnerProfile partner = partnerProfileRepository.findById(req.getDeliveryPartnerId())
                .orElseThrow(() -> new ResourceNotFoundException("Delivery partner not found: " + req.getDeliveryPartnerId()));

        List<CodCollection> unsettled = collectionRepository.findUnsettledCollections(partner.getId());
        if (req.getCodCollectionIds() != null && !req.getCodCollectionIds().isEmpty()) {
            Set<Long> wanted = Set.copyOf(req.getCodCollectionIds());
            unsettled = unsettled.stream().filter(c -> wanted.contains(c.getId())).toList();
        }
        if (unsettled.isEmpty()) {
            throw new BadRequestException("No unsettled COD collections found for partner " + partner.getUser().getFullName() + ".");
        }

        BigDecimal totalCollected = unsettled.stream()
                .map(CodCollection::getCollectedAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal settledAmount = req.getSettledAmount().setScale(2, RoundingMode.HALF_UP);
        if (settledAmount.compareTo(totalCollected) > 0) {
            throw new BadRequestException("Settled amount INR " + settledAmount + " exceeds unsettled collections INR " + totalCollected + ".");
        }

        User verifier = userRepository.findById(actorUserId).orElse(null);
        CodSettlement settlement = new CodSettlement();
        settlement.setSettlementReference(erpNumberService.nextNumber("CODS"));
        settlement.setDeliveryPartner(partner);
        settlement.setTotalCollectedAmount(totalCollected);
        settlement.setSettledAmount(settledAmount);
        settlement.setSettlementMethod(StringUtils.hasText(req.getSettlementMethod()) ? req.getSettlementMethod().trim().toUpperCase() : "CASH");
        settlement.setSettlementReferenceExternal(StringUtils.hasText(req.getSettlementReferenceExternal()) ? req.getSettlementReferenceExternal().trim() : null);
        settlement.setSettlementDate(req.getSettlementDate() != null ? req.getSettlementDate() : LocalDate.now());
        settlement.setStatus(CodSettlementStatus.SETTLED);
        settlement.setVerifiedBy(verifier);
        settlement.setVerifiedAt(Instant.now());
        settlement.setNotes(StringUtils.hasText(req.getNotes()) ? req.getNotes().trim() : null);
        settlement = settlementRepository.save(settlement);

        for (CodCollection col : unsettled) {
            CodSettlementAllocation alloc = new CodSettlementAllocation();
            alloc.setSettlement(settlement);
            alloc.setCodCollection(col);
            alloc.setAllocatedAmount(col.getCollectedAmount());
            allocationRepository.save(alloc);

            col.setVerificationStatus("SETTLED");
            collectionRepository.save(col);
        }

        erpAuditService.record(
                actorUserId,
                "ADMIN",
                "COD_SETTLEMENT_CREATED",
                "COD_SETTLEMENT",
                settlement.getId(),
                null,
                Map.of("reference", settlement.getSettlementReference(), "partnerId", partner.getId(), "settledAmount", settledAmount),
                "Verified partner COD batch settlement",
                httpRequest
        );
        return toSettlementDto(settlement);
    }

    @Transactional(readOnly = true)
    public PagedResponse<DeliveryPhase8Dtos.CodSettlementDto> searchSettlements(
            Long partnerId,
            CodSettlementStatus status,
            int page,
            int size
    ) {
        return PagedResponse.from(
                settlementRepository.searchSettlements(partnerId, status, PageRequest.of(page, size))
                        .map(this::toSettlementDto)
        );
    }

    @Transactional(readOnly = true)
    public PagedResponse<DeliveryPhase8Dtos.CodSettlementDto> listPartnerSettlements(Long partnerUserId, int page, int size) {
        DeliveryPartnerProfile partner = partnerProfileRepository.findByUserId(partnerUserId)
                .orElseThrow(() -> new ForbiddenActionException("Delivery partner profile not found."));
        return PagedResponse.from(
                settlementRepository.findByDeliveryPartnerIdOrderByCreatedAtDesc(partner.getId(), PageRequest.of(page, size))
                        .map(this::toSettlementDto)
        );
    }

    private Set<Long> findSettledCollectionIds() {
        return allocationRepository.findAll().stream()
                .map(a -> a.getCodCollection().getId())
                .collect(Collectors.toSet());
    }

    private DeliveryPhase8Dtos.CodCollectionDto toCollectionDto(CodCollection c, boolean settled) {
        return DeliveryPhase8Dtos.CodCollectionDto.builder()
                .id(c.getId())
                .deliveryId(c.getDelivery().getId())
                .trackingNumber(c.getDelivery().getTrackingNumber())
                .orderId(c.getOrder().getId())
                .orderNumber(c.getOrder().getOrderNumber())
                .deliveryPartnerId(c.getDeliveryPartner().getId())
                .deliveryPartnerName(c.getDeliveryPartner().getUser().getFullName())
                .expectedAmount(c.getExpectedAmount())
                .collectedAmount(c.getCollectedAmount())
                .collectionMethod(c.getCollectionMethod())
                .collectedAt(c.getCollectedAt())
                .verificationStatus(c.getVerificationStatus())
                .settled(settled)
                .build();
    }

    private DeliveryPhase8Dtos.CodSettlementDto toSettlementDto(CodSettlement s) {
        return DeliveryPhase8Dtos.CodSettlementDto.builder()
                .id(s.getId())
                .settlementReference(s.getSettlementReference())
                .deliveryPartnerId(s.getDeliveryPartner().getId())
                .deliveryPartnerName(s.getDeliveryPartner().getUser().getFullName())
                .totalCollectedAmount(s.getTotalCollectedAmount())
                .settledAmount(s.getSettledAmount())
                .settlementMethod(s.getSettlementMethod())
                .settlementReferenceExternal(s.getSettlementReferenceExternal())
                .settlementDate(s.getSettlementDate())
                .status(s.getStatus())
                .verifiedByName(s.getVerifiedBy() != null ? s.getVerifiedBy().getFullName() : null)
                .verifiedAt(s.getVerifiedAt())
                .notes(s.getNotes())
                .createdAt(s.getCreatedAt())
                .build();
    }
}
