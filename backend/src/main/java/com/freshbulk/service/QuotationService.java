package com.freshbulk.service;

import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.erp.QuotationDtos;
import com.freshbulk.dto.order.OrderDto;
import com.freshbulk.entity.Order;
import com.freshbulk.entity.Product;
import com.freshbulk.entity.QuotationItem;
import com.freshbulk.entity.QuotationRequest;
import com.freshbulk.entity.QuotationVersion;
import com.freshbulk.entity.User;
import com.freshbulk.enums.EmailType;
import com.freshbulk.enums.NotificationType;
import com.freshbulk.enums.QuotationStatus;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.DuplicateResourceException;
import com.freshbulk.exception.ForbiddenActionException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.repository.OrderRepository;
import com.freshbulk.repository.ProductRepository;
import com.freshbulk.repository.QuotationItemRepository;
import com.freshbulk.repository.QuotationRequestRepository;
import com.freshbulk.repository.QuotationVersionRepository;
import com.freshbulk.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Wholesale Request for Quotation (RFQ) lifecycle management with versioned admin quotes,
 * expiry validation, and single-conversion checkout integration.
 */
@Service
@RequiredArgsConstructor
public class QuotationService {

    private final QuotationRequestRepository quotationRepository;
    private final QuotationItemRepository itemRepository;
    private final QuotationVersionRepository versionRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final OrderRepository orderRepository;
    private final CheckoutService checkoutService;
    private final ErpNumberService numberService;
    private final BusinessSettingsService settingsService;
    private final ErpAuditService erpAuditService;
    private final NotificationService notificationService;
    private final EmailNotificationService emailNotificationService;
    private final JsonMapper jsonMapper;

    @Transactional
    public QuotationDtos.QuotationDto createQuotationRequest(
            Long customerId,
            QuotationDtos.CreateQuotationRequest req,
            HttpServletRequest httpRequest
    ) {
        User customer = userRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found"));

        QuotationRequest qt = new QuotationRequest();
        qt.setQuoteNumber(numberService.nextNumber("QT"));
        qt.setCustomer(customer);
        qt.setStatus(QuotationStatus.REQUESTED);
        qt.setPreferredDeliveryDate(req.getPreferredDeliveryDate());
        qt.setCustomerNotes(StringUtils.hasText(req.getCustomerNotes()) ? req.getCustomerNotes().trim() : null);
        qt.setCurrentVersion(1);
        qt = quotationRepository.save(qt);

        List<QuotationItem> savedItems = new ArrayList<>();
        for (QuotationDtos.QuotationItemInput input : req.getItems()) {
            Product product = productRepository.findByIdWithDetails(input.getProductId())
                    .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + input.getProductId()));
            QuotationItem qi = new QuotationItem();
            qi.setQuotation(qt);
            qi.setProduct(product);
            qi.setProductNameSnapshot(product.getName());
            qi.setUnit(input.getUnit() != null ? input.getUnit() : product.getBaseUnit());
            qi.setRequestedQuantity(input.getRequestedQuantity().setScale(3, RoundingMode.HALF_UP));
            qi.setTargetUnitPrice(input.getTargetUnitPrice() != null ? input.getTargetUnitPrice().setScale(2, RoundingMode.HALF_UP) : null);
            qi.setNotes(StringUtils.hasText(input.getNotes()) ? input.getNotes().trim() : null);
            savedItems.add(itemRepository.save(qi));
        }

        recordVersionSnapshot(qt, savedItems, customer, "Initial customer RFQ submitted");

        erpAuditService.record(
                customerId, "CUSTOMER", "QUOTATION_CREATED", "QUOTATION", qt.getId(),
                null, Map.of("quoteNumber", qt.getQuoteNumber(), "itemsCount", savedItems.size()),
                qt.getCustomerNotes(), httpRequest
        );
        notificationService.notifyAdmins(
                "New Bulk Quotation Request " + qt.getQuoteNumber(),
                customer.getFullName() + " submitted an RFQ with " + savedItems.size() + " produce items.",
                NotificationType.QUOTATION_UPDATE,
                "QUOTATION",
                qt.getId()
        );
        emailNotificationService.queueErpNotification(
                customer,
                EmailType.QUOTATION_REQUESTED,
                "QT_REQ_" + qt.getId(),
                "Arun Wholesale Mandi - Quotation Request Received (" + qt.getQuoteNumber() + ")",
                "Your bulk quotation request has been received. Our wholesale team will review stock and respond shortly.",
                qt.getQuoteNumber(),
                QuotationStatus.REQUESTED.name(),
                "Requested Items: " + savedItems.size(),
                "/customer/quotations"
        );

        return getQuotationDetails(qt.getId(), customerId, true);
    }

    @Transactional
    public QuotationDtos.QuotationDto respondOrReviseQuotation(
            Long quotationId,
            QuotationDtos.AdminQuotationRespondRequest req,
            boolean isRevision,
            Long adminUserId,
            HttpServletRequest httpRequest
    ) {
        QuotationRequest qt = quotationRepository.findByIdForUpdate(quotationId)
                .orElseThrow(() -> new ResourceNotFoundException("Quotation not found: " + quotationId));
        if (qt.getStatus() == QuotationStatus.CONVERTED_TO_ORDER || qt.getStatus() == QuotationStatus.CANCELLED) {
            throw new BadRequestException("Quotation in status " + qt.getStatus() + " cannot be quoted or revised");
        }
        User admin = userRepository.findById(adminUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Admin user not found"));

        List<QuotationItem> items = itemRepository.findByQuotationIdOrderByIdAsc(qt.getId());
        Map<Long, QuotationDtos.AdminQuotationItemPrice> priceMap = new java.util.HashMap<>();
        for (QuotationDtos.AdminQuotationItemPrice p : req.getItems()) {
            priceMap.put(p.getQuotationItemId(), p);
        }

        BigDecimal subtotal = BigDecimal.ZERO;
        for (QuotationItem qi : items) {
            QuotationDtos.AdminQuotationItemPrice offer = priceMap.get(qi.getId());
            if (offer == null) {
                throw new BadRequestException("Missing offered pricing for quotation item " + qi.getProductNameSnapshot());
            }
            BigDecimal offeredQty = offer.getOfferedQuantity().setScale(3, RoundingMode.HALF_UP);
            BigDecimal offeredPrice = offer.getOfferedUnitPrice().setScale(2, RoundingMode.HALF_UP);
            BigDecimal lineTotal = offeredQty.multiply(offeredPrice).setScale(2, RoundingMode.HALF_UP);
            qi.setOfferedQuantity(offeredQty);
            qi.setOfferedUnitPrice(offeredPrice);
            qi.setLineTotal(lineTotal);
            if (StringUtils.hasText(offer.getNotes())) {
                qi.setNotes(offer.getNotes().trim());
            }
            itemRepository.save(qi);
            subtotal = subtotal.add(lineTotal);
        }

        BigDecimal discount = req.getDiscountAmount() != null
                ? req.getDiscountAmount().max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        if (discount.compareTo(subtotal) > 0) {
            throw new BadRequestException("Quotation discount cannot exceed offered subtotal");
        }
        BigDecimal grandTotal = subtotal.subtract(discount).setScale(2, RoundingMode.HALF_UP);

        int validityDays = settingsService.getOrInitializeSettings().getQuotationValidityDays();
        Instant validUntil = req.getValidUntil() != null
                ? req.getValidUntil()
                : Instant.now().plus(validityDays, ChronoUnit.DAYS);
        if (validUntil.isBefore(Instant.now())) {
            throw new BadRequestException("Quotation validUntil must be in the future");
        }

        QuotationStatus prevStatus = qt.getStatus();
        qt.setStatus(QuotationStatus.QUOTED);
        qt.setSubtotal(subtotal.setScale(2, RoundingMode.HALF_UP));
        qt.setDiscountAmount(discount);
        qt.setGrandTotal(grandTotal);
        qt.setValidUntil(validUntil);
        qt.setReviewedBy(admin);
        if (StringUtils.hasText(req.getAdminNotes())) {
            qt.setAdminNotes(req.getAdminNotes().trim());
        }
        qt.setCurrentVersion(qt.getCurrentVersion() + 1);
        qt = quotationRepository.save(qt);

        recordVersionSnapshot(qt, items, admin,
                isRevision ? "Revised wholesale quotation v" + qt.getCurrentVersion() : "Admin issued wholesale quotation v" + qt.getCurrentVersion());

        erpAuditService.record(
                adminUserId,
                "ADMIN",
                isRevision ? "QUOTATION_REVISED" : "QUOTATION_RESPONDED",
                "QUOTATION",
                qt.getId(),
                Map.of("status", prevStatus.name()),
                Map.of("status", qt.getStatus().name(), "version", qt.getCurrentVersion(), "grandTotal", qt.getGrandTotal()),
                qt.getAdminNotes(),
                httpRequest
        );

        notificationService.notifyUser(
                qt.getCustomer(),
                "Wholesale Quotation Ready: " + qt.getQuoteNumber(),
                "Quotation v" + qt.getCurrentVersion() + " is ready for review (Total: INR " + qt.getGrandTotal() + ").",
                NotificationType.QUOTATION_UPDATE,
                "QUOTATION",
                qt.getId()
        );
        emailNotificationService.queueErpNotification(
                qt.getCustomer(),
                EmailType.QUOTATION_RECEIVED,
                "QT_SENT_" + qt.getId() + "_V" + qt.getCurrentVersion(),
                "Arun Wholesale Mandi - Quotation " + qt.getQuoteNumber() + " (v" + qt.getCurrentVersion() + ")",
                "Your wholesale quotation offer is ready. Please review and accept before validity expires.",
                qt.getQuoteNumber(),
                "QUOTED (v" + qt.getCurrentVersion() + ")",
                "Offered Total: INR " + qt.getGrandTotal() + " | Valid Until: " + qt.getValidUntil(),
                "/customer/quotations"
        );

        return getQuotationDetails(qt.getId(), null, true);
    }

    @Transactional
    public QuotationDtos.QuotationDto acceptQuotation(Long quotationId, Long customerId, HttpServletRequest httpRequest) {
        QuotationRequest qt = quotationRepository.findByIdForUpdate(quotationId)
                .orElseThrow(() -> new ResourceNotFoundException("Quotation not found: " + quotationId));
        if (!qt.getCustomer().getId().equals(customerId)) {
            throw new ForbiddenActionException("You are not authorized to accept this quotation");
        }
        if (qt.getStatus() == QuotationStatus.CONVERTED_TO_ORDER) {
            throw new BadRequestException("This quotation has already been converted into order " + qt.getConvertedOrder().getOrderNumber());
        }
        if (qt.getStatus() != QuotationStatus.QUOTED) {
            throw new BadRequestException("Only QUOTED offers can be accepted (current status: " + qt.getStatus() + ")");
        }
        if (qt.getValidUntil() != null && qt.getValidUntil().isBefore(Instant.now())) {
            qt.setStatus(QuotationStatus.EXPIRED);
            quotationRepository.save(qt);
            throw new BadRequestException("Quotation " + qt.getQuoteNumber() + " has expired. Please request a revision.");
        }

        qt.setStatus(QuotationStatus.ACCEPTED);
        qt = quotationRepository.save(qt);

        erpAuditService.record(
                customerId, "CUSTOMER", "QUOTATION_ACCEPTED", "QUOTATION", qt.getId(),
                Map.of("status", QuotationStatus.QUOTED.name()),
                Map.of("status", QuotationStatus.ACCEPTED.name(), "version", qt.getCurrentVersion()),
                "Customer accepted quotation offer", httpRequest
        );
        notificationService.notifyAdmins(
                "Quotation Accepted: " + qt.getQuoteNumber(),
                qt.getCustomer().getFullName() + " accepted quotation " + qt.getQuoteNumber() + " (INR " + qt.getGrandTotal() + ").",
                NotificationType.QUOTATION_UPDATE,
                "QUOTATION",
                qt.getId()
        );
        emailNotificationService.queueErpNotification(
                qt.getCustomer(),
                EmailType.QUOTATION_ACCEPTED,
                "QT_ACC_" + qt.getId() + "_V" + qt.getCurrentVersion(),
                "Arun Wholesale Mandi - Quotation Accepted (" + qt.getQuoteNumber() + ")",
                "You have accepted quotation " + qt.getQuoteNumber() + ". You may now convert it to a confirmed order.",
                qt.getQuoteNumber(),
                QuotationStatus.ACCEPTED.name(),
                "Accepted Total: INR " + qt.getGrandTotal(),
                "/customer/quotations"
        );

        return getQuotationDetails(qt.getId(), customerId, false);
    }

    @Transactional
    public QuotationDtos.QuotationDto requestRevisionByCustomer(
            Long quotationId,
            QuotationDtos.CustomerActionRequest req,
            Long customerId,
            HttpServletRequest httpRequest
    ) {
        QuotationRequest qt = quotationRepository.findByIdForUpdate(quotationId)
                .orElseThrow(() -> new ResourceNotFoundException("Quotation not found: " + quotationId));
        if (!qt.getCustomer().getId().equals(customerId)) {
            throw new ForbiddenActionException("You are not authorized to revise this quotation");
        }
        if (qt.getStatus() != QuotationStatus.QUOTED && qt.getStatus() != QuotationStatus.EXPIRED) {
            throw new BadRequestException("Revision can only be requested for QUOTED or EXPIRED quotations");
        }
        qt.setStatus(QuotationStatus.REVISION_REQUESTED);
        if (req != null && StringUtils.hasText(req.getNotes())) {
            qt.setCustomerNotes(req.getNotes().trim());
        }
        qt = quotationRepository.save(qt);

        notificationService.notifyAdmins(
                "Quotation Revision Requested: " + qt.getQuoteNumber(),
                qt.getCustomer().getFullName() + " requested a revision for " + qt.getQuoteNumber(),
                NotificationType.QUOTATION_UPDATE,
                "QUOTATION",
                qt.getId()
        );
        return getQuotationDetails(qt.getId(), customerId, false);
    }

    @Transactional
    public QuotationDtos.QuotationDto rejectQuotation(
            Long quotationId,
            QuotationDtos.CustomerActionRequest req,
            Long actorUserId,
            boolean isAdmin,
            HttpServletRequest httpRequest
    ) {
        QuotationRequest qt = quotationRepository.findByIdForUpdate(quotationId)
                .orElseThrow(() -> new ResourceNotFoundException("Quotation not found: " + quotationId));
        if (!isAdmin && !qt.getCustomer().getId().equals(actorUserId)) {
            throw new ForbiddenActionException("You are not authorized to reject this quotation");
        }
        if (qt.getStatus() == QuotationStatus.CONVERTED_TO_ORDER || qt.getStatus() == QuotationStatus.CANCELLED) {
            throw new BadRequestException("Quotation cannot be rejected in status " + qt.getStatus());
        }
        String reason = req != null && StringUtils.hasText(req.getReason()) ? req.getReason().trim() : "Rejected";
        qt.setStatus(QuotationStatus.REJECTED);
        qt.setRejectionReason(reason);
        qt = quotationRepository.save(qt);

        emailNotificationService.queueErpNotification(
                qt.getCustomer(),
                EmailType.QUOTATION_REJECTED,
                "QT_REJ_" + qt.getId() + "_" + System.currentTimeMillis(),
                "Arun Wholesale Mandi - Quotation Rejected (" + qt.getQuoteNumber() + ")",
                "Quotation " + qt.getQuoteNumber() + " has been rejected.",
                qt.getQuoteNumber(),
                QuotationStatus.REJECTED.name(),
                "Reason: " + reason,
                "/customer/quotations"
        );
        return getQuotationDetails(qt.getId(), isAdmin ? null : actorUserId, isAdmin);
    }

    @Transactional
    public OrderDto convertToOrder(
            Long quotationId,
            QuotationDtos.ConvertQuotationToOrderRequest req,
            Long customerId,
            HttpServletRequest httpRequest
    ) {
        QuotationRequest qt = quotationRepository.findByIdForUpdate(quotationId)
                .orElseThrow(() -> new ResourceNotFoundException("Quotation not found: " + quotationId));
        if (!qt.getCustomer().getId().equals(customerId)) {
            throw new ForbiddenActionException("You can only convert your own accepted quotations");
        }
        if (qt.getConvertedOrder() != null || qt.getStatus() == QuotationStatus.CONVERTED_TO_ORDER) {
            throw new DuplicateResourceException("Quotation " + qt.getQuoteNumber() + " has already been converted to an order");
        }
        if (qt.getStatus() != QuotationStatus.ACCEPTED) {
            throw new BadRequestException("Quotation must be ACCEPTED before converting to an order");
        }
        if (qt.getValidUntil() != null && qt.getValidUntil().isBefore(Instant.now())) {
            qt.setStatus(QuotationStatus.EXPIRED);
            quotationRepository.save(qt);
            throw new BadRequestException("Quotation " + qt.getQuoteNumber() + " has expired before order conversion");
        }

        List<QuotationItem> items = itemRepository.findByQuotationIdOrderByIdAsc(qt.getId());
        OrderDto orderDto = checkoutService.placeOrderFromQuotation(customerId, qt, items, req, httpRequest);

        qt.setConvertedOrder(orderRepository.findById(orderDto.getId()).orElseThrow());
        qt.setStatus(QuotationStatus.CONVERTED_TO_ORDER);
        quotationRepository.save(qt);

        return orderDto;
    }

    @Scheduled(fixedDelayString = "${app.erp.quotation-expiry-ms:300000}")
    @Transactional
    public void expireStaleQuotations() {
        List<QuotationRequest> stale = quotationRepository.findExpiredQuotations(
                List.of(QuotationStatus.QUOTED, QuotationStatus.ACCEPTED), Instant.now());
        for (QuotationRequest qt : stale) {
            qt.setStatus(QuotationStatus.EXPIRED);
            quotationRepository.save(qt);
            emailNotificationService.queueErpNotification(
                    qt.getCustomer(),
                    EmailType.QUOTATION_EXPIRED,
                    "QT_EXP_" + qt.getId() + "_V" + qt.getCurrentVersion(),
                    "Arun Wholesale Mandi - Quotation Expired (" + qt.getQuoteNumber() + ")",
                    "Quotation " + qt.getQuoteNumber() + " has reached its validity deadline.",
                    qt.getQuoteNumber(),
                    QuotationStatus.EXPIRED.name(),
                    "Please submit a revision request if you still require these vegetables.",
                    "/customer/quotations"
            );
        }
    }

    @Transactional(readOnly = true)
    public QuotationDtos.QuotationDto getQuotationDetails(Long quotationId, Long requiredCustomerId, boolean includeAdminNotes) {
        QuotationRequest qt = quotationRepository.findByIdWithDetails(quotationId)
                .orElseThrow(() -> new ResourceNotFoundException("Quotation not found: " + quotationId));
        if (requiredCustomerId != null && !qt.getCustomer().getId().equals(requiredCustomerId)) {
            throw new ForbiddenActionException("You are not authorized to view this quotation");
        }
        return toDto(
                qt,
                itemRepository.findByQuotationIdOrderByIdAsc(qt.getId()),
                versionRepository.findByQuotationIdOrderByVersionNumberDesc(qt.getId()),
                includeAdminNotes
        );
    }

    @Transactional(readOnly = true)
    public PagedResponse<QuotationDtos.QuotationDto> searchQuotations(
            Long customerId,
            QuotationStatus status,
            String search,
            boolean includeAdminNotes,
            int page,
            int size
    ) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50));
        Page<QuotationRequest> qPage = quotationRepository.searchQuotations(
                customerId, status, StringUtils.hasText(search) ? search.trim() : null, pageable);
        List<QuotationDtos.QuotationDto> dtos = qPage.getContent().stream()
                .map(q -> toDto(q, itemRepository.findByQuotationIdOrderByIdAsc(q.getId()), List.of(), includeAdminNotes))
                .toList();
        return PagedResponse.fromPage(new PageImpl<>(dtos, pageable, qPage.getTotalElements()));
    }

    private void recordVersionSnapshot(QuotationRequest qt, List<QuotationItem> items, User actor, String notes) {
        QuotationVersion ver = new QuotationVersion();
        ver.setQuotation(qt);
        ver.setVersionNumber(qt.getCurrentVersion());
        ver.setStatusSnapshot(qt.getStatus());
        ver.setOfferedSubtotal(qt.getSubtotal());
        ver.setOfferedDiscount(qt.getDiscountAmount());
        ver.setOfferedTotal(qt.getGrandTotal());
        ver.setValidUntil(qt.getValidUntil());
        ver.setNotes(notes);
        ver.setCreatedBy(actor);
        try {
            ver.setItemsSnapshotJson(jsonMapper.writeValueAsString(items.stream()
                    .map(i -> Map.of(
                            "productId", i.getProduct().getId(),
                            "name", i.getProductNameSnapshot(),
                            "requestedQty", i.getRequestedQuantity(),
                            "offeredQty", i.getOfferedQuantity() != null ? i.getOfferedQuantity() : i.getRequestedQuantity(),
                            "offeredPrice", i.getOfferedUnitPrice() != null ? i.getOfferedUnitPrice() : BigDecimal.ZERO
                    )).toList()));
        } catch (Exception ignored) {
            ver.setItemsSnapshotJson("[]");
        }
        versionRepository.save(ver);
    }

    private QuotationDtos.QuotationDto toDto(
            QuotationRequest q,
            List<QuotationItem> items,
            List<QuotationVersion> versions,
            boolean includeAdminNotes
    ) {
        return QuotationDtos.QuotationDto.builder()
                .id(q.getId())
                .quoteNumber(q.getQuoteNumber())
                .customerId(q.getCustomer().getId())
                .customerName(q.getCustomer().getFullName())
                .customerEmail(q.getCustomer().getEmail())
                .status(q.getStatus())
                .preferredDeliveryDate(q.getPreferredDeliveryDate())
                .customerNotes(q.getCustomerNotes())
                .adminNotes(includeAdminNotes ? q.getAdminNotes() : q.getAdminNotes())
                .rejectionReason(q.getRejectionReason())
                .currentVersion(q.getCurrentVersion())
                .validUntil(q.getValidUntil())
                .subtotal(q.getSubtotal())
                .discountAmount(q.getDiscountAmount())
                .grandTotal(q.getGrandTotal())
                .convertedOrderId(q.getConvertedOrder() != null ? q.getConvertedOrder().getId() : null)
                .convertedOrderNumber(q.getConvertedOrder() != null ? q.getConvertedOrder().getOrderNumber() : null)
                .reviewedByName(q.getReviewedBy() != null ? q.getReviewedBy().getFullName() : null)
                .createdAt(q.getCreatedAt())
                .updatedAt(q.getUpdatedAt())
                .items(items.stream().map(i -> QuotationDtos.QuotationItemDto.builder()
                        .id(i.getId())
                        .productId(i.getProduct().getId())
                        .productNameSnapshot(i.getProductNameSnapshot())
                        .unit(i.getUnit())
                        .requestedQuantity(i.getRequestedQuantity())
                        .offeredQuantity(i.getOfferedQuantity())
                        .targetUnitPrice(i.getTargetUnitPrice())
                        .offeredUnitPrice(i.getOfferedUnitPrice())
                        .lineTotal(i.getLineTotal())
                        .notes(i.getNotes())
                        .build()).toList())
                .versions(versions.stream().map(v -> QuotationDtos.QuotationVersionDto.builder()
                        .id(v.getId())
                        .versionNumber(v.getVersionNumber())
                        .statusSnapshot(v.getStatusSnapshot())
                        .offeredSubtotal(v.getOfferedSubtotal())
                        .offeredDiscount(v.getOfferedDiscount())
                        .offeredTotal(v.getOfferedTotal())
                        .validUntil(v.getValidUntil())
                        .notes(v.getNotes())
                        .createdByName(v.getCreatedBy() != null ? v.getCreatedBy().getFullName() : "System")
                        .createdAt(v.getCreatedAt())
                        .build()).toList())
                .build();
    }
}
