package com.freshbulk.service;

import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.erp.PurchaseDtos;
import com.freshbulk.entity.Product;
import com.freshbulk.entity.PurchaseOrder;
import com.freshbulk.entity.PurchaseOrderHistory;
import com.freshbulk.entity.PurchaseOrderItem;
import com.freshbulk.entity.SupplierProfile;
import com.freshbulk.entity.User;
import com.freshbulk.enums.EmailType;
import com.freshbulk.enums.NotificationType;
import com.freshbulk.enums.PurchaseStatus;
import com.freshbulk.enums.VerificationStatus;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.repository.ProductRepository;
import com.freshbulk.repository.PurchaseOrderHistoryRepository;
import com.freshbulk.repository.PurchaseOrderItemRepository;
import com.freshbulk.repository.PurchaseOrderRepository;
import com.freshbulk.repository.SupplierProfileRepository;
import com.freshbulk.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Wholesale supplier purchase request and purchase order lifecycle management.
 * Creating or approving purchase orders does not modify sellable inventory until Goods Receipt acceptance.
 */
@Service
@RequiredArgsConstructor
public class PurchaseService {

    private final PurchaseOrderRepository poRepository;
    private final PurchaseOrderItemRepository itemRepository;
    private final PurchaseOrderHistoryRepository historyRepository;
    private final SupplierProfileRepository supplierProfileRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final ErpNumberService numberService;
    private final BusinessSettingsService settingsService;
    private final ErpAuditService erpAuditService;
    private final NotificationService notificationService;
    private final EmailNotificationService emailNotificationService;

    @Transactional
    public PurchaseDtos.PurchaseOrderDto createPurchaseOrder(
            PurchaseDtos.CreatePurchaseRequest req,
            Long actorUserId,
            HttpServletRequest httpRequest
    ) {
        SupplierProfile supplier = supplierProfileRepository.findById(req.getSupplierId())
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found: " + req.getSupplierId()));
        if (supplier.getVerificationStatus() != VerificationStatus.APPROVED) {
            throw new BadRequestException("Cannot create purchase order for an unapproved supplier");
        }
        User actor = userRepository.findById(actorUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found"));

        PurchaseOrder po = new PurchaseOrder();
        po.setPoNumber(numberService.nextNumber("PO"));
        po.setSupplier(supplier);
        po.setPurchaseDate(req.getPurchaseDate() != null ? req.getPurchaseDate() : LocalDate.now(settingsService.getConfiguredZone()));
        po.setExpectedDeliveryDate(req.getExpectedDeliveryDate());
        po.setCreatedBy(actor);
        applyChargesAndItems(po, req, true);

        boolean approvalRequired = settingsService.getOrInitializeSettings().isPurchaseApprovalRequired();
        if (req.isSubmitImmediately()) {
            po.setPurchaseStatus(approvalRequired ? PurchaseStatus.PENDING_APPROVAL : PurchaseStatus.APPROVED);
            po.setSubmittedBy(actor);
            po.setSubmittedAt(Instant.now());
            if (!approvalRequired) {
                po.setApprovedBy(actor);
                po.setApprovedAt(Instant.now());
            }
        } else {
            po.setPurchaseStatus(PurchaseStatus.DRAFT);
        }

        po = poRepository.save(po);
        saveItemsForOrder(po, req.getItems());

        recordHistory(po, null, po.getPurchaseStatus(), "PO_CREATED", actor, req.getNotes());
        erpAuditService.record(
                actorUserId,
                "ADMIN",
                "PURCHASE_CREATED",
                "PURCHASE_ORDER",
                po.getId(),
                null,
                Map.of("poNumber", po.getPoNumber(), "status", po.getPurchaseStatus().name(), "grandTotal", po.getGrandTotal()),
                "Purchase order created",
                httpRequest
        );

        emailNotificationService.queueErpNotification(
                supplier.getUser(),
                EmailType.PURCHASE_ORDER_CREATED,
                "PO_CREATED_" + po.getId(),
                "Arun Wholesale Mandi - Purchase Order " + po.getPoNumber(),
                "A wholesale purchase order has been created for your supplier account.",
                po.getPoNumber(),
                po.getPurchaseStatus().name(),
                "Purchase Date: " + po.getPurchaseDate() + " | Grand Total: INR " + po.getGrandTotal(),
                "/supplier/purchase-orders"
        );

        return getPurchaseOrder(po.getId());
    }

    @Transactional
    public PurchaseDtos.PurchaseOrderDto updatePurchaseOrder(
            Long poId,
            PurchaseDtos.CreatePurchaseRequest req,
            Long actorUserId,
            HttpServletRequest httpRequest
    ) {
        PurchaseOrder po = poRepository.findByIdForUpdate(poId)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase order not found: " + poId));
        if (po.getPurchaseStatus() != PurchaseStatus.DRAFT && po.getPurchaseStatus() != PurchaseStatus.REJECTED) {
            throw new BadRequestException("Only DRAFT or REJECTED purchase orders can be modified");
        }
        SupplierProfile supplier = supplierProfileRepository.findById(req.getSupplierId())
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found: " + req.getSupplierId()));
        User actor = userRepository.findById(actorUserId).orElse(null);

        PurchaseStatus prev = po.getPurchaseStatus();
        po.setSupplier(supplier);
        if (req.getPurchaseDate() != null) po.setPurchaseDate(req.getPurchaseDate());
        po.setExpectedDeliveryDate(req.getExpectedDeliveryDate());
        applyChargesAndItems(po, req, false);
        if (prev == PurchaseStatus.REJECTED) {
            po.setPurchaseStatus(PurchaseStatus.DRAFT);
            po.setRejectionReason(null);
        }
        po = poRepository.save(po);
        itemRepository.deleteByPurchaseOrderId(po.getId());
        saveItemsForOrder(po, req.getItems());

        recordHistory(po, prev, po.getPurchaseStatus(), "PO_UPDATED", actor, req.getNotes());
        return getPurchaseOrder(po.getId());
    }

    @Transactional
    public PurchaseDtos.PurchaseOrderDto submitPurchaseOrder(Long poId, Long actorUserId, HttpServletRequest httpRequest) {
        PurchaseOrder po = poRepository.findByIdForUpdate(poId)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase order not found: " + poId));
        if (po.getPurchaseStatus() != PurchaseStatus.DRAFT && po.getPurchaseStatus() != PurchaseStatus.REJECTED) {
            throw new BadRequestException("Only DRAFT or REJECTED purchase orders can be submitted");
        }
        User actor = userRepository.findById(actorUserId).orElse(null);
        PurchaseStatus prev = po.getPurchaseStatus();
        boolean approvalRequired = settingsService.getOrInitializeSettings().isPurchaseApprovalRequired();
        PurchaseStatus next = approvalRequired ? PurchaseStatus.PENDING_APPROVAL : PurchaseStatus.APPROVED;

        po.setPurchaseStatus(next);
        po.setSubmittedBy(actor);
        po.setSubmittedAt(Instant.now());
        if (!approvalRequired) {
            po.setApprovedBy(actor);
            po.setApprovedAt(Instant.now());
        }
        po = poRepository.save(po);

        recordHistory(po, prev, next, "PO_SUBMITTED", actor, "Submitted for approval");
        notificationService.notifyUser(
                po.getSupplier().getUser(),
                "Purchase Order Submitted: " + po.getPoNumber(),
                "Purchase Order " + po.getPoNumber() + " status is now " + next.name(),
                NotificationType.PURCHASE_UPDATE,
                "PURCHASE_ORDER",
                po.getId()
        );
        return getPurchaseOrder(po.getId());
    }

    @Transactional
    public PurchaseDtos.PurchaseOrderDto approvePurchaseOrder(
            Long poId,
            PurchaseDtos.ApprovalActionRequest req,
            Long actorUserId,
            HttpServletRequest httpRequest
    ) {
        PurchaseOrder po = poRepository.findByIdForUpdate(poId)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase order not found: " + poId));
        if (po.getPurchaseStatus() != PurchaseStatus.PENDING_APPROVAL && po.getPurchaseStatus() != PurchaseStatus.DRAFT) {
            throw new BadRequestException("Purchase order in status " + po.getPurchaseStatus() + " cannot be approved");
        }
        User approver = userRepository.findById(actorUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Approver not found"));

        PurchaseStatus prev = po.getPurchaseStatus();
        boolean sendImmediately = req != null && req.isSendToSupplierImmediately();
        PurchaseStatus next = sendImmediately ? PurchaseStatus.SENT_TO_SUPPLIER : PurchaseStatus.APPROVED;

        po.setPurchaseStatus(next);
        po.setApprovedBy(approver);
        po.setApprovedAt(Instant.now());
        po.setRejectionReason(null);
        po = poRepository.save(po);

        String remarks = req != null && StringUtils.hasText(req.getRemarks()) ? req.getRemarks().trim() : "Approved for procurement";
        recordHistory(po, prev, next, sendImmediately ? "PO_APPROVED_AND_SENT" : "PO_APPROVED", approver, remarks);

        erpAuditService.record(
                actorUserId,
                "ADMIN",
                "PURCHASE_APPROVED",
                "PURCHASE_ORDER",
                po.getId(),
                Map.of("status", prev.name()),
                Map.of("status", next.name()),
                remarks,
                httpRequest
        );

        notificationService.notifyUser(
                po.getSupplier().getUser(),
                "Purchase Order " + next.name() + ": " + po.getPoNumber(),
                "Purchase order " + po.getPoNumber() + " (INR " + po.getGrandTotal() + ") has been approved.",
                NotificationType.PURCHASE_UPDATE,
                "PURCHASE_ORDER",
                po.getId()
        );

        emailNotificationService.queueErpNotification(
                po.getSupplier().getUser(),
                sendImmediately ? EmailType.PURCHASE_ORDER_SENT : EmailType.PURCHASE_ORDER_APPROVED,
                "PO_APPROVED_" + po.getId(),
                "Arun Wholesale Mandi - Purchase Order Approved (" + po.getPoNumber() + ")",
                "Your purchase order has been approved and is ready for wholesale delivery.",
                po.getPoNumber(),
                next.name(),
                "Expected Delivery: " + (po.getExpectedDeliveryDate() != null ? po.getExpectedDeliveryDate() : "Scheduled") + " | Grand Total: INR " + po.getGrandTotal(),
                "/supplier/purchase-orders"
        );

        return getPurchaseOrder(po.getId());
    }

    @Transactional
    public PurchaseDtos.PurchaseOrderDto sendToSupplier(Long poId, Long actorUserId, HttpServletRequest httpRequest) {
        PurchaseOrder po = poRepository.findByIdForUpdate(poId)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase order not found: " + poId));
        if (po.getPurchaseStatus() != PurchaseStatus.APPROVED) {
            throw new BadRequestException("Only APPROVED purchase orders can be sent to supplier");
        }
        User actor = userRepository.findById(actorUserId).orElse(null);
        po.setPurchaseStatus(PurchaseStatus.SENT_TO_SUPPLIER);
        po = poRepository.save(po);
        recordHistory(po, PurchaseStatus.APPROVED, PurchaseStatus.SENT_TO_SUPPLIER, "PO_SENT_TO_SUPPLIER", actor, "Dispatched PO to supplier");
        emailNotificationService.queueErpNotification(
                po.getSupplier().getUser(),
                EmailType.PURCHASE_ORDER_SENT,
                "PO_SENT_" + po.getId(),
                "Arun Wholesale Mandi - Purchase Order Sent (" + po.getPoNumber() + ")",
                "Purchase order " + po.getPoNumber() + " has been issued for delivery.",
                po.getPoNumber(),
                PurchaseStatus.SENT_TO_SUPPLIER.name(),
                "Expected Delivery: " + (po.getExpectedDeliveryDate() != null ? po.getExpectedDeliveryDate() : "As scheduled"),
                "/supplier/purchase-orders"
        );
        return getPurchaseOrder(po.getId());
    }

    @Transactional
    public PurchaseDtos.PurchaseOrderDto rejectPurchaseOrder(
            Long poId,
            PurchaseDtos.ApprovalActionRequest req,
            Long actorUserId,
            HttpServletRequest httpRequest
    ) {
        PurchaseOrder po = poRepository.findByIdForUpdate(poId)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase order not found: " + poId));
        if (po.getPurchaseStatus() != PurchaseStatus.PENDING_APPROVAL && po.getPurchaseStatus() != PurchaseStatus.DRAFT) {
            throw new BadRequestException("Only DRAFT or PENDING_APPROVAL purchase orders can be rejected");
        }
        String reason = req != null && StringUtils.hasText(req.getReason())
                ? req.getReason().trim()
                : (req != null && StringUtils.hasText(req.getRemarks()) ? req.getRemarks().trim() : null);
        if (!StringUtils.hasText(reason)) {
            throw new BadRequestException("A rejection reason is required");
        }
        User actor = userRepository.findById(actorUserId).orElse(null);
        PurchaseStatus prev = po.getPurchaseStatus();
        po.setPurchaseStatus(PurchaseStatus.REJECTED);
        po.setRejectionReason(reason);
        po = poRepository.save(po);

        recordHistory(po, prev, PurchaseStatus.REJECTED, "PO_REJECTED", actor, reason);
        erpAuditService.record(
                actorUserId, "ADMIN", "PURCHASE_REJECTED", "PURCHASE_ORDER", po.getId(),
                Map.of("status", prev.name()), Map.of("status", PurchaseStatus.REJECTED.name()), reason, httpRequest
        );
        emailNotificationService.queueErpNotification(
                po.getSupplier().getUser(),
                EmailType.PURCHASE_ORDER_REJECTED,
                "PO_REJECTED_" + po.getId() + "_" + System.currentTimeMillis(),
                "Arun Wholesale Mandi - Purchase Order Rejected (" + po.getPoNumber() + ")",
                "Purchase order " + po.getPoNumber() + " was rejected.",
                po.getPoNumber(),
                PurchaseStatus.REJECTED.name(),
                "Reason: " + reason,
                "/supplier/purchase-orders"
        );
        return getPurchaseOrder(po.getId());
    }

    @Transactional
    public PurchaseDtos.PurchaseOrderDto cancelPurchaseOrder(
            Long poId,
            PurchaseDtos.ApprovalActionRequest req,
            Long actorUserId,
            HttpServletRequest httpRequest
    ) {
        PurchaseOrder po = poRepository.findByIdForUpdate(poId)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase order not found: " + poId));
        if (po.getPurchaseStatus() == PurchaseStatus.PARTIALLY_RECEIVED
                || po.getPurchaseStatus() == PurchaseStatus.RECEIVED
                || po.getPurchaseStatus() == PurchaseStatus.COMPLETED) {
            throw new BadRequestException("Cannot cancel a purchase order that already has received goods");
        }
        if (po.getPurchaseStatus() == PurchaseStatus.CANCELLED) {
            throw new BadRequestException("Purchase order is already cancelled");
        }
        User actor = userRepository.findById(actorUserId).orElse(null);
        PurchaseStatus prev = po.getPurchaseStatus();
        po.setPurchaseStatus(PurchaseStatus.CANCELLED);
        po = poRepository.save(po);
        String reason = req != null && StringUtils.hasText(req.getReason()) ? req.getReason().trim() : "Cancelled by admin";
        recordHistory(po, prev, PurchaseStatus.CANCELLED, "PO_CANCELLED", actor, reason);
        return getPurchaseOrder(po.getId());
    }

    @Transactional(readOnly = true)
    public PurchaseDtos.PurchaseOrderDto getPurchaseOrder(Long poId) {
        PurchaseOrder po = poRepository.findByIdWithDetails(poId)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase order not found: " + poId));
        List<PurchaseOrderItem> items = itemRepository.findByPurchaseOrderIdOrderByIdAsc(poId);
        List<PurchaseOrderHistory> history = historyRepository.findByPurchaseOrderIdOrderByCreatedAtAsc(poId);
        return toDto(po, items, history);
    }

    @Transactional(readOnly = true)
    public List<PurchaseDtos.PurchaseHistoryDto> getPurchaseHistory(Long poId) {
        if (!poRepository.existsById(poId)) {
            throw new ResourceNotFoundException("Purchase order not found: " + poId);
        }
        return historyRepository.findByPurchaseOrderIdOrderByCreatedAtAsc(poId)
                .stream().map(this::toHistoryDto).toList();
    }

    @Transactional(readOnly = true)
    public PagedResponse<PurchaseDtos.PurchaseOrderDto> searchPurchaseOrders(
            Long supplierId,
            PurchaseStatus status,
            LocalDate fromDate,
            LocalDate toDate,
            String search,
            int page,
            int size
    ) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50));
        Page<PurchaseOrder> poPage = poRepository.searchPurchaseOrders(
                supplierId, status, fromDate, toDate, StringUtils.hasText(search) ? search.trim() : null, pageable);
        List<PurchaseDtos.PurchaseOrderDto> dtos = poPage.getContent().stream()
                .map(po -> toDto(po, itemRepository.findByPurchaseOrderIdOrderByIdAsc(po.getId()), List.of()))
                .toList();
        return PagedResponse.fromPage(new PageImpl<>(dtos, pageable, poPage.getTotalElements()));
    }

    public void recordHistory(PurchaseOrder po, PurchaseStatus prev, PurchaseStatus next, String action, User actor, String remarks) {
        PurchaseOrderHistory h = new PurchaseOrderHistory();
        h.setPurchaseOrder(po);
        h.setPreviousStatus(prev);
        h.setNewStatus(next);
        h.setAction(action);
        h.setActor(actor);
        h.setRemarks(remarks != null && remarks.length() > 500 ? remarks.substring(0, 500) : remarks);
        historyRepository.save(h);
    }

    private void applyChargesAndItems(PurchaseOrder po, PurchaseDtos.CreatePurchaseRequest req, boolean init) {
        BigDecimal discount = nonNeg(req.getDiscountAmount());
        BigDecimal transport = nonNeg(req.getTransportationCharges());
        BigDecimal loading = nonNeg(req.getLoadingCharges());
        BigDecimal unloading = nonNeg(req.getUnloadingCharges());
        BigDecimal other = nonNeg(req.getOtherExpenses());

        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal totalTax = BigDecimal.ZERO;
        for (PurchaseDtos.PurchaseItemInput item : req.getItems()) {
            BigDecimal lineSub = item.getOrderedQuantity().multiply(item.getUnitPurchasePrice()).setScale(2, RoundingMode.HALF_UP);
            BigDecimal lineTax = nonNeg(item.getTaxAmount());
            subtotal = subtotal.add(lineSub);
            totalTax = totalTax.add(lineTax);
        }

        BigDecimal grandTotal = subtotal.subtract(discount)
                .add(transport).add(loading).add(unloading).add(other).add(totalTax)
                .max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);

        po.setSubtotal(subtotal.setScale(2, RoundingMode.HALF_UP));
        po.setDiscountAmount(discount);
        po.setTransportationCharges(transport);
        po.setLoadingCharges(loading);
        po.setUnloadingCharges(unloading);
        po.setOtherExpenses(other);
        po.setTaxAmount(totalTax.setScale(2, RoundingMode.HALF_UP));
        po.setGrandTotal(grandTotal);
        po.setNotes(StringUtils.hasText(req.getNotes()) ? req.getNotes().trim() : null);
    }

    private void saveItemsForOrder(PurchaseOrder po, List<PurchaseDtos.PurchaseItemInput> inputs) {
        List<PurchaseOrderItem> entities = new ArrayList<>();
        for (PurchaseDtos.PurchaseItemInput input : inputs) {
            Product product = productRepository.findByIdWithDetails(input.getProductId())
                    .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + input.getProductId()));
            PurchaseOrderItem item = new PurchaseOrderItem();
            item.setPurchaseOrder(po);
            item.setProduct(product);
            item.setProductNameSnapshot(product.getName());
            item.setOrderedQuantity(input.getOrderedQuantity().setScale(3, RoundingMode.HALF_UP));
            item.setPurchasingUnit(input.getPurchasingUnit() != null ? input.getPurchasingUnit() : product.getBaseUnit());
            item.setUnitPurchasePrice(input.getUnitPurchasePrice().setScale(2, RoundingMode.HALF_UP));
            item.setQualityGrade(input.getQualityGrade() != null ? input.getQualityGrade() : product.getQualityGrade());
            item.setTaxAmount(nonNeg(input.getTaxAmount()));
            BigDecimal lineTotal = item.getOrderedQuantity()
                    .multiply(item.getUnitPurchasePrice())
                    .add(item.getTaxAmount())
                    .setScale(2, RoundingMode.HALF_UP);
            item.setLineTotal(lineTotal);
            item.setExpectedArrivalDate(input.getExpectedArrivalDate() != null ? input.getExpectedArrivalDate() : po.getExpectedDeliveryDate());
            entities.add(item);
        }
        itemRepository.saveAll(entities);
    }

    private BigDecimal nonNeg(BigDecimal v) {
        return v != null ? v.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    private PurchaseDtos.PurchaseOrderDto toDto(PurchaseOrder po, List<PurchaseOrderItem> items, List<PurchaseOrderHistory> history) {
        return PurchaseDtos.PurchaseOrderDto.builder()
                .id(po.getId())
                .poNumber(po.getPoNumber())
                .supplierId(po.getSupplier().getId())
                .supplierName(po.getSupplier().getSupplierName())
                .purchaseDate(po.getPurchaseDate())
                .expectedDeliveryDate(po.getExpectedDeliveryDate())
                .purchaseStatus(po.getPurchaseStatus())
                .paymentStatus(po.getPaymentStatus())
                .subtotal(po.getSubtotal())
                .discountAmount(po.getDiscountAmount())
                .transportationCharges(po.getTransportationCharges())
                .loadingCharges(po.getLoadingCharges())
                .unloadingCharges(po.getUnloadingCharges())
                .otherExpenses(po.getOtherExpenses())
                .taxAmount(po.getTaxAmount())
                .grandTotal(po.getGrandTotal())
                .notes(po.getNotes())
                .rejectionReason(po.getRejectionReason())
                .createdByName(po.getCreatedBy() != null ? po.getCreatedBy().getFullName() : null)
                .approvedByName(po.getApprovedBy() != null ? po.getApprovedBy().getFullName() : null)
                .submittedAt(po.getSubmittedAt())
                .approvedAt(po.getApprovedAt())
                .createdAt(po.getCreatedAt())
                .updatedAt(po.getUpdatedAt())
                .items(items.stream().map(i -> PurchaseDtos.PurchaseOrderItemDto.builder()
                        .id(i.getId())
                        .productId(i.getProduct().getId())
                        .productNameSnapshot(i.getProductNameSnapshot())
                        .orderedQuantity(i.getOrderedQuantity())
                        .receivedQuantity(i.getReceivedQuantity())
                        .acceptedQuantity(i.getAcceptedQuantity())
                        .rejectedQuantity(i.getRejectedQuantity())
                        .damagedQuantity(i.getDamagedQuantity())
                        .remainingReceivableQuantity(i.getRemainingReceivableQuantity())
                        .purchasingUnit(i.getPurchasingUnit())
                        .unitPurchasePrice(i.getUnitPurchasePrice())
                        .qualityGrade(i.getQualityGrade())
                        .taxAmount(i.getTaxAmount())
                        .lineTotal(i.getLineTotal())
                        .expectedArrivalDate(i.getExpectedArrivalDate())
                        .build()).toList())
                .history(history.stream().map(this::toHistoryDto).toList())
                .build();
    }

    private PurchaseDtos.PurchaseHistoryDto toHistoryDto(PurchaseOrderHistory h) {
        return PurchaseDtos.PurchaseHistoryDto.builder()
                .id(h.getId())
                .previousStatus(h.getPreviousStatus())
                .newStatus(h.getNewStatus())
                .action(h.getAction())
                .actorName(h.getActor() != null ? h.getActor().getFullName() : "System")
                .remarks(h.getRemarks())
                .createdAt(h.getCreatedAt())
                .build();
    }
}
