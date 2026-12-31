package com.freshbulk.service;

import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.erp.ReturnAndOrderExtDtos;
import com.freshbulk.entity.CustomerReturn;
import com.freshbulk.entity.CustomerReturnItem;
import com.freshbulk.entity.GoodsReceipt;
import com.freshbulk.entity.GoodsReceiptItem;
import com.freshbulk.entity.InventoryBatch;
import com.freshbulk.entity.InventoryMovement;
import com.freshbulk.entity.Order;
import com.freshbulk.entity.OrderItem;
import com.freshbulk.entity.Product;
import com.freshbulk.entity.PurchaseOrder;
import com.freshbulk.entity.PurchaseReturn;
import com.freshbulk.entity.PurchaseReturnItem;
import com.freshbulk.entity.SupplierProfile;
import com.freshbulk.entity.User;
import com.freshbulk.enums.BatchStatus;
import com.freshbulk.enums.CustomerLedgerEntryType;
import com.freshbulk.enums.CustomerReturnStatus;
import com.freshbulk.enums.EmailType;
import com.freshbulk.enums.InventoryMovementType;
import com.freshbulk.enums.NotificationType;
import com.freshbulk.enums.OrderStatus;
import com.freshbulk.enums.ProductStatus;
import com.freshbulk.enums.PurchaseReturnStatus;
import com.freshbulk.enums.ReturnItemDisposition;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.ForbiddenActionException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.repository.CustomerReturnItemRepository;
import com.freshbulk.repository.CustomerReturnRepository;
import com.freshbulk.repository.GoodsReceiptItemRepository;
import com.freshbulk.repository.GoodsReceiptRepository;
import com.freshbulk.repository.InventoryBatchRepository;
import com.freshbulk.repository.InventoryCostRecordRepository;
import com.freshbulk.repository.InventoryMovementRepository;
import com.freshbulk.repository.OrderItemRepository;
import com.freshbulk.repository.OrderRepository;
import com.freshbulk.repository.ProductRepository;
import com.freshbulk.repository.PurchaseOrderRepository;
import com.freshbulk.repository.PurchaseReturnItemRepository;
import com.freshbulk.repository.PurchaseReturnRepository;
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
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Customer product returns (inspection-driven batch restoration or loss recording)
 * and supplier purchase returns (with duplicate credit prevention and negative-stock safety).
 */
@Service
@RequiredArgsConstructor
public class ReturnService {

    private final CustomerReturnRepository customerReturnRepository;
    private final CustomerReturnItemRepository customerReturnItemRepository;
    private final PurchaseReturnRepository purchaseReturnRepository;
    private final PurchaseReturnItemRepository purchaseReturnItemRepository;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final GoodsReceiptRepository goodsReceiptRepository;
    private final GoodsReceiptItemRepository goodsReceiptItemRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final SupplierProfileRepository supplierProfileRepository;
    private final InventoryBatchRepository batchRepository;
    private final InventoryCostRecordRepository costRecordRepository;
    private final InventoryMovementRepository movementRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final CustomerLedgerService customerLedgerService;
    private final SupplierLedgerService supplierLedgerService;
    private final InventoryCostService inventoryCostService;
    private final InventoryManagementService inventoryManagementService;
    private final BusinessSettingsService settingsService;
    private final ErpNumberService numberService;
    private final ErpAuditService erpAuditService;
    private final NotificationService notificationService;
    private final EmailNotificationService emailNotificationService;

    // ==================== CUSTOMER RETURNS ====================

    @Transactional
    public ReturnAndOrderExtDtos.CustomerReturnDto createCustomerReturn(
            Long customerId,
            ReturnAndOrderExtDtos.CreateCustomerReturnRequest req,
            HttpServletRequest httpRequest
    ) {
        Order order = orderRepository.findByIdWithDetails(req.getOrderId())
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + req.getOrderId()));
        if (!order.getCustomer().getId().equals(customerId)) {
            throw new ForbiddenActionException("You can only submit return requests for your own orders");
        }
        if (order.getOrderStatus() != OrderStatus.DELIVERED) {
            throw new BadRequestException("Returns are only allowed for DELIVERED wholesale orders");
        }
        int windowHours = settingsService.getOrInitializeSettings().getReturnWindowHours();
        Instant deliveredAt = order.getDeliveredAt() != null ? order.getDeliveredAt() : order.getUpdatedAt();
        if (deliveredAt != null && deliveredAt.plus(windowHours, ChronoUnit.HOURS).isBefore(Instant.now())) {
            throw new BadRequestException("Return eligibility window (" + windowHours + " hours for perishable vegetables) has expired");
        }

        User customer = order.getCustomer();
        List<OrderItem> orderItems = orderItemRepository.findByOrderIdOrderByIdAsc(order.getId());
        Map<Long, OrderItem> orderItemMap = new HashMap<>();
        for (OrderItem oi : orderItems) {
            orderItemMap.put(oi.getId(), oi);
        }

        CustomerReturn cr = new CustomerReturn();
        cr.setReturnNumber(numberService.nextNumber("RET"));
        cr.setOrder(order);
        cr.setCustomer(customer);
        cr.setStatus(CustomerReturnStatus.REQUESTED);
        cr.setReason(req.getReason());
        cr.setCustomerNotes(StringUtils.hasText(req.getCustomerNotes()) ? req.getCustomerNotes().trim() : null);
        cr.setSupportingImageUrl(StringUtils.hasText(req.getSupportingImageUrl()) ? req.getSupportingImageUrl().trim() : null);
        cr = customerReturnRepository.save(cr);

        BigDecimal totalCredit = BigDecimal.ZERO;
        List<CustomerReturnItem> savedItems = new ArrayList<>();
        for (ReturnAndOrderExtDtos.CustomerReturnItemInput input : req.getItems()) {
            OrderItem oi = orderItemMap.get(input.getOrderItemId());
            if (oi == null) {
                throw new BadRequestException("Order item " + input.getOrderItemId() + " does not belong to order " + order.getOrderNumber());
            }
            BigDecimal qty = input.getReturnedQuantity().setScale(3, RoundingMode.HALF_UP);
            BigDecimal alreadyReturned = customerReturnItemRepository.sumSubmittedReturnQuantityForOrderItem(oi.getId());
            BigDecimal remainingReturnable = oi.getQuantity().subtract(alreadyReturned != null ? alreadyReturned : BigDecimal.ZERO);
            if (qty.compareTo(remainingReturnable) > 0) {
                throw new BadRequestException(
                        "Return quantity (" + qty + ") exceeds remaining returnable quantity (" + remainingReturnable
                                + ") for " + oi.getProductNameSnapshot());
            }
            BigDecimal lineCredit = qty.multiply(oi.getUnitPrice()).setScale(2, RoundingMode.HALF_UP);
            totalCredit = totalCredit.add(lineCredit);

            CustomerReturnItem cri = new CustomerReturnItem();
            cri.setCustomerReturn(cr);
            cri.setOrderItem(oi);
            cri.setProduct(oi.getProduct());
            cri.setReturnedQuantity(qty);
            cri.setUnit(oi.getUnit());
            cri.setUnitPriceSnapshot(oi.getUnitPrice());
            cri.setLineCreditAmount(lineCredit);
            cri.setDisposition(ReturnItemDisposition.PENDING_INSPECTION);
            savedItems.add(customerReturnItemRepository.save(cri));
        }

        cr.setTotalRefundCredit(totalCredit.setScale(2, RoundingMode.HALF_UP));
        cr = customerReturnRepository.save(cr);

        notificationService.notifyAdmins(
                "New Customer Return Request: " + cr.getReturnNumber(),
                customer.getFullName() + " requested a return for order " + order.getOrderNumber() + " (INR " + cr.getTotalRefundCredit() + ").",
                NotificationType.RETURN_UPDATE,
                "CUSTOMER_RETURN",
                cr.getId()
        );
        emailNotificationService.queueErpNotification(
                customer,
                EmailType.RETURN_REQUESTED,
                "RET_REQ_" + cr.getId(),
                "Arun Wholesale Mandi - Return Request Submitted (" + cr.getReturnNumber() + ")",
                "Your vegetable return request has been submitted for administrator review.",
                cr.getReturnNumber(),
                CustomerReturnStatus.REQUESTED.name(),
                "Order: " + order.getOrderNumber() + " | Estimated Credit: INR " + cr.getTotalRefundCredit(),
                "/customer/returns"
        );

        return toCustomerReturnDto(cr, savedItems);
    }

    @Transactional
    public ReturnAndOrderExtDtos.CustomerReturnDto approveCustomerReturn(
            Long returnId,
            String adminNotes,
            Long actorUserId,
            HttpServletRequest httpRequest
    ) {
        CustomerReturn cr = customerReturnRepository.findByIdForUpdate(returnId)
                .orElseThrow(() -> new ResourceNotFoundException("Return not found: " + returnId));
        if (cr.getStatus() != CustomerReturnStatus.REQUESTED && cr.getStatus() != CustomerReturnStatus.UNDER_REVIEW) {
            throw new BadRequestException("Return in status " + cr.getStatus() + " cannot be approved");
        }
        User approver = userRepository.findById(actorUserId).orElse(null);
        cr.setStatus(CustomerReturnStatus.APPROVED);
        cr.setApprovedBy(approver);
        cr.setApprovedAt(Instant.now());
        if (StringUtils.hasText(adminNotes)) cr.setAdminNotes(adminNotes.trim());
        cr = customerReturnRepository.save(cr);

        erpAuditService.record(
                actorUserId, "ADMIN", "RETURN_APPROVED", "CUSTOMER_RETURN", cr.getId(),
                null, Map.of("returnNumber", cr.getReturnNumber(), "status", CustomerReturnStatus.APPROVED.name()),
                adminNotes, httpRequest
        );
        notificationService.notifyUser(
                cr.getCustomer(),
                "Return Approved: " + cr.getReturnNumber(),
                "Your return request " + cr.getReturnNumber() + " has been approved for pickup/inspection.",
                NotificationType.RETURN_UPDATE,
                "CUSTOMER_RETURN",
                cr.getId()
        );
        emailNotificationService.queueErpNotification(
                cr.getCustomer(),
                EmailType.RETURN_APPROVED,
                "RET_APP_" + cr.getId(),
                "Arun Wholesale Mandi - Return Approved (" + cr.getReturnNumber() + ")",
                "Your return request has been approved and is awaiting goods receipt and inspection.",
                cr.getReturnNumber(),
                CustomerReturnStatus.APPROVED.name(),
                "Order: " + cr.getOrder().getOrderNumber(),
                "/customer/returns"
        );
        return getCustomerReturn(cr.getId(), null);
    }

    @Transactional
    public ReturnAndOrderExtDtos.CustomerReturnDto rejectCustomerReturn(
            Long returnId,
            String reason,
            Long actorUserId,
            HttpServletRequest httpRequest
    ) {
        CustomerReturn cr = customerReturnRepository.findByIdForUpdate(returnId)
                .orElseThrow(() -> new ResourceNotFoundException("Return not found: " + returnId));
        if (cr.getStatus() == CustomerReturnStatus.COMPLETED || cr.getStatus() == CustomerReturnStatus.REJECTED) {
            throw new BadRequestException("Return in status " + cr.getStatus() + " cannot be rejected");
        }
        cr.setStatus(CustomerReturnStatus.REJECTED);
        cr.setRejectionReason(reason.trim());
        cr = customerReturnRepository.save(cr);

        erpAuditService.record(
                actorUserId, "ADMIN", "RETURN_REJECTED", "CUSTOMER_RETURN", cr.getId(),
                null, Map.of("returnNumber", cr.getReturnNumber(), "status", CustomerReturnStatus.REJECTED.name()),
                reason, httpRequest
        );
        notificationService.notifyUser(
                cr.getCustomer(),
                "Return Rejected: " + cr.getReturnNumber(),
                "Return request " + cr.getReturnNumber() + " was rejected: " + reason,
                NotificationType.RETURN_UPDATE,
                "CUSTOMER_RETURN",
                cr.getId()
        );
        emailNotificationService.queueErpNotification(
                cr.getCustomer(),
                EmailType.RETURN_REJECTED,
                "RET_REJ_" + cr.getId(),
                "Arun Wholesale Mandi - Return Request Rejected (" + cr.getReturnNumber() + ")",
                "Your return request was not approved.",
                cr.getReturnNumber(),
                CustomerReturnStatus.REJECTED.name(),
                "Reason: " + reason,
                "/customer/returns"
        );
        return getCustomerReturn(cr.getId(), null);
    }

    @Transactional
    public ReturnAndOrderExtDtos.CustomerReturnDto inspectAndCompleteCustomerReturn(
            Long returnId,
            ReturnAndOrderExtDtos.InspectCustomerReturnRequest req,
            Long actorUserId,
            HttpServletRequest httpRequest
    ) {
        CustomerReturn cr = customerReturnRepository.findByIdForUpdate(returnId)
                .orElseThrow(() -> new ResourceNotFoundException("Return not found: " + returnId));
        if (cr.getStatus() == CustomerReturnStatus.COMPLETED) {
            throw new BadRequestException("Return " + cr.getReturnNumber() + " has already been completed");
        }
        if (cr.getStatus() != CustomerReturnStatus.APPROVED && cr.getStatus() != CustomerReturnStatus.RECEIVED) {
            throw new BadRequestException("Return must be APPROVED or RECEIVED before inspection and completion");
        }
        User inspector = userRepository.findById(actorUserId).orElse(null);

        List<CustomerReturnItem> items = customerReturnItemRepository.findByCustomerReturnIdOrderByIdAsc(cr.getId());
        Map<Long, ReturnAndOrderExtDtos.InspectReturnItemInput> inputMap = new HashMap<>();
        for (ReturnAndOrderExtDtos.InspectReturnItemInput inp : req.getItems()) {
            inputMap.put(inp.getReturnItemId(), inp);
        }

        LocalDate today = LocalDate.now(settingsService.getConfiguredZone());
        for (CustomerReturnItem item : items) {
            ReturnAndOrderExtDtos.InspectReturnItemInput insp = inputMap.get(item.getId());
            if (insp == null || insp.getDisposition() == ReturnItemDisposition.PENDING_INSPECTION) {
                throw new BadRequestException("Inspection disposition is required for " + item.getProduct().getName());
            }
            item.setDisposition(insp.getDisposition());
            item.setInspectionNotes(StringUtils.hasText(insp.getInspectionNotes()) ? insp.getInspectionNotes().trim() : null);

            Product product = item.getProduct();
            BigDecimal qty = item.getReturnedQuantity().setScale(3, RoundingMode.HALF_UP);
            BigDecimal historicalUnitCost = resolveOrderItemUnitCost(cr.getOrder().getId(), item.getOrderItem().getId(), product);

            if (insp.getDisposition() == ReturnItemDisposition.SELLABLE) {
                BigDecimal stockBefore = inventoryManagementService.calculateCurrentSellable(product.getId());
                InventoryBatch restored = new InventoryBatch();
                restored.setProduct(product);
                restored.setSupplier(product.getSupplier());
                restored.setBatchNumber("RET-" + cr.getId() + "-" + item.getId());
                restored.setUnitOfMeasure(item.getUnit());
                restored.setReceivedQuantity(qty);
                restored.setAvailableQuantity(qty);
                restored.setReservedQuantity(BigDecimal.ZERO.setScale(3));
                restored.setDamagedQuantity(BigDecimal.ZERO.setScale(3));
                restored.setPurchasePrice(historicalUnitCost);
                restored.setLandedUnitCost(historicalUnitCost);
                restored.setReceivedDate(today);
                restored.setBatchStatus(BatchStatus.AVAILABLE);
                restored.setInspectionNotes("Restored sellable stock from return " + cr.getReturnNumber());
                restored = batchRepository.save(restored);
                item.setRestoredBatch(restored);

                BigDecimal stockAfter = stockBefore.add(qty).setScale(3, RoundingMode.HALF_UP);
                InventoryMovement mv = new InventoryMovement();
                mv.setProduct(product);
                mv.setInventoryBatch(restored);
                mv.setMovementType(InventoryMovementType.RETURN);
                mv.setQuantity(qty);
                mv.setStockBefore(stockBefore);
                mv.setStockAfter(stockAfter);
                mv.setReferenceType("CUSTOMER_RETURN");
                mv.setReferenceId(cr.getId());
                mv.setReason("Sellable return restored via inspection");
                mv.setPerformedBy(inspector);
                movementRepository.save(mv);

                if (product.getProductStatus() == ProductStatus.OUT_OF_STOCK) {
                    product.setProductStatus(ProductStatus.ACTIVE);
                    productRepository.save(product);
                }

                inventoryCostService.recordCustomerReturnRestore(
                        restored, product, cr.getOrder(), item.getOrderItem(), cr.getId(), qty, historicalUnitCost);
            } else {
                // DAMAGED / QUARANTINED / DISCARDED must NEVER enter sellable stock
                inventoryCostService.recordCustomerReturnLoss(
                        product, cr.getOrder(), item.getOrderItem(), cr.getId(), qty, historicalUnitCost);
            }
            customerReturnItemRepository.save(item);
        }

        cr.setStatus(CustomerReturnStatus.COMPLETED);
        cr.setInspectedBy(inspector);
        cr.setInspectedAt(Instant.now());
        if (StringUtils.hasText(req.getAdminNotes())) {
            cr.setAdminNotes(req.getAdminNotes().trim());
        }
        cr = customerReturnRepository.save(cr);

        // Post customer ledger credit adjustment cleanly (no duplicate online refunds)
        if (cr.getTotalRefundCredit().compareTo(BigDecimal.ZERO) > 0) {
            customerLedgerService.postEntry(
                    cr.getCustomer(),
                    CustomerLedgerEntryType.RETURN_CREDIT,
                    BigDecimal.ZERO,
                    cr.getTotalRefundCredit(),
                    today,
                    null,
                    cr.getOrder(),
                    null,
                    null,
                    "Approved return credit " + cr.getReturnNumber() + " for order " + cr.getOrder().getOrderNumber(),
                    inspector
            );
        }

        erpAuditService.record(
                actorUserId, "ADMIN", "RETURN_COMPLETED", "CUSTOMER_RETURN", cr.getId(),
                null, Map.of("returnNumber", cr.getReturnNumber(), "creditAmount", cr.getTotalRefundCredit()),
                cr.getAdminNotes(), httpRequest
        );
        emailNotificationService.queueErpNotification(
                cr.getCustomer(),
                EmailType.RETURN_COMPLETED,
                "RET_COMP_" + cr.getId(),
                "Arun Wholesale Mandi - Return Completed (" + cr.getReturnNumber() + ")",
                "Your return inspection is complete and your ledger credit has been posted.",
                cr.getReturnNumber(),
                CustomerReturnStatus.COMPLETED.name(),
                "Posted Ledger Credit: INR " + cr.getTotalRefundCredit(),
                "/customer/returns"
        );

        return getCustomerReturn(cr.getId(), null);
    }

    @Transactional(readOnly = true)
    public ReturnAndOrderExtDtos.CustomerReturnDto getCustomerReturn(Long returnId, Long requiredCustomerId) {
        CustomerReturn cr = customerReturnRepository.findByIdWithDetails(returnId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer return not found: " + returnId));
        if (requiredCustomerId != null && !cr.getCustomer().getId().equals(requiredCustomerId)) {
            throw new ForbiddenActionException("Unauthorized access to return record");
        }
        return toCustomerReturnDto(cr, customerReturnItemRepository.findByCustomerReturnIdOrderByIdAsc(returnId));
    }

    @Transactional(readOnly = true)
    public PagedResponse<ReturnAndOrderExtDtos.CustomerReturnDto> searchCustomerReturns(
            Long customerId, CustomerReturnStatus status, String search, int page, int size
    ) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50));
        Page<CustomerReturn> p = customerReturnRepository.searchCustomerReturns(
                customerId, status, StringUtils.hasText(search) ? search.trim() : null, pageable);
        List<ReturnAndOrderExtDtos.CustomerReturnDto> dtos = p.getContent().stream()
                .map(c -> toCustomerReturnDto(c, customerReturnItemRepository.findByCustomerReturnIdOrderByIdAsc(c.getId())))
                .toList();
        return PagedResponse.fromPage(new PageImpl<>(dtos, pageable, p.getTotalElements()));
    }

    // ==================== PURCHASE RETURNS ====================

    @Transactional
    public ReturnAndOrderExtDtos.PurchaseReturnDto createPurchaseReturn(
            ReturnAndOrderExtDtos.CreatePurchaseReturnRequest req,
            Long actorUserId,
            HttpServletRequest httpRequest
    ) {
        SupplierProfile supplier = supplierProfileRepository.findById(req.getSupplierId())
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found: " + req.getSupplierId()));
        PurchaseOrder po = purchaseOrderRepository.findById(req.getPurchaseOrderId())
                .orElseThrow(() -> new ResourceNotFoundException("Purchase order not found: " + req.getPurchaseOrderId()));
        if (!po.getSupplier().getId().equals(supplier.getId())) {
            throw new BadRequestException("Purchase order does not belong to selected supplier");
        }
        GoodsReceipt grn = req.getGoodsReceiptId() != null
                ? goodsReceiptRepository.findById(req.getGoodsReceiptId())
                .orElseThrow(() -> new ResourceNotFoundException("Goods receipt not found"))
                : null;
        User actor = userRepository.findById(actorUserId).orElse(null);

        PurchaseReturn pr = new PurchaseReturn();
        pr.setReturnNumber(numberService.nextNumber("PRET"));
        pr.setSupplier(supplier);
        pr.setPurchaseOrder(po);
        pr.setGoodsReceipt(grn);
        pr.setStatus(PurchaseReturnStatus.REQUESTED);
        pr.setReason(req.getReason().trim());
        pr.setNotes(StringUtils.hasText(req.getNotes()) ? req.getNotes().trim() : null);
        pr.setCreatedBy(actor);
        pr = purchaseReturnRepository.save(pr);

        BigDecimal totalCredit = BigDecimal.ZERO;
        List<PurchaseReturnItem> savedItems = new ArrayList<>();
        for (ReturnAndOrderExtDtos.PurchaseReturnItemInput input : req.getItems()) {
            GoodsReceiptItem grni = goodsReceiptItemRepository.findById(input.getGoodsReceiptItemId())
                    .orElseThrow(() -> new ResourceNotFoundException("Goods receipt item not found: " + input.getGoodsReceiptItemId()));
            BigDecimal qty = input.getReturnedQuantity().setScale(3, RoundingMode.HALF_UP);
            BigDecimal alreadyReturned = purchaseReturnItemRepository.sumReturnedForGrnItem(grni.getId());
            BigDecimal maxReturnable = grni.getReceivedQuantity().subtract(alreadyReturned != null ? alreadyReturned : BigDecimal.ZERO);
            if (qty.compareTo(maxReturnable) > 0) {
                throw new BadRequestException("Return quantity (" + qty + ") exceeds remaining returnable GRN quantity (" + maxReturnable + ")");
            }

            BigDecimal unitCost = grni.getUnitPurchasePrice();
            BigDecimal lineCredit = qty.multiply(unitCost).setScale(2, RoundingMode.HALF_UP);
            totalCredit = totalCredit.add(lineCredit);

            PurchaseReturnItem pri = new PurchaseReturnItem();
            pri.setPurchaseReturn(pr);
            pri.setGoodsReceiptItem(grni);
            pri.setProduct(grni.getProduct());
            pri.setInventoryBatch(grni.getInventoryBatch());
            pri.setReturnedQuantity(qty);
            pri.setUnit(grni.getPurchaseOrderItem().getPurchasingUnit());
            pri.setUnitCostSnapshot(unitCost);
            pri.setLineCreditAmount(lineCredit);
            pri.setPreviouslyAccepted(input.isPreviouslyAccepted());
            pri.setReason(StringUtils.hasText(input.getReason()) ? input.getReason().trim() : req.getReason().trim());
            savedItems.add(purchaseReturnItemRepository.save(pri));
        }

        pr.setTotalCreditAmount(totalCredit.setScale(2, RoundingMode.HALF_UP));
        pr = purchaseReturnRepository.save(pr);
        return toPurchaseReturnDto(pr, savedItems);
    }

    @Transactional
    public ReturnAndOrderExtDtos.PurchaseReturnDto approveAndCompletePurchaseReturn(
            Long returnId,
            Long actorUserId,
            HttpServletRequest httpRequest
    ) {
        PurchaseReturn pr = purchaseReturnRepository.findByIdForUpdate(returnId)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase return not found: " + returnId));
        if (pr.getStatus() == PurchaseReturnStatus.COMPLETED) {
            throw new BadRequestException("Purchase return already completed; duplicate supplier return credits prevented");
        }
        if (pr.getStatus() == PurchaseReturnStatus.CANCELLED) {
            throw new BadRequestException("Cancelled purchase return cannot be approved");
        }
        User actor = userRepository.findById(actorUserId).orElse(null);

        List<PurchaseReturnItem> items = purchaseReturnItemRepository.findByPurchaseReturnIdOrderByIdAsc(pr.getId());
        for (PurchaseReturnItem item : items) {
            if (item.isPreviouslyAccepted() && item.getInventoryBatch() != null) {
                InventoryBatch batch = batchRepository.findByIdForUpdate(item.getInventoryBatch().getId())
                        .orElseThrow(() -> new ResourceNotFoundException("Batch not found for purchase return"));
                BigDecimal qty = item.getReturnedQuantity().setScale(3, RoundingMode.HALF_UP);
                if (qty.compareTo(batch.getSellableQuantity()) > 0) {
                    throw new BadRequestException("Insufficient unreserved sellable stock on batch "
                            + batch.getBatchNumber() + " to process supplier return");
                }
                BigDecimal stockBefore = inventoryManagementService.calculateCurrentSellable(item.getProduct().getId());
                batch.setAvailableQuantity(batch.getAvailableQuantity().subtract(qty).setScale(3, RoundingMode.HALF_UP));
                inventoryManagementService.refreshBatchStatusFromQuantities(batch, item.getProduct().getLowStockThreshold());
                batchRepository.save(batch);

                BigDecimal stockAfter = stockBefore.subtract(qty).max(BigDecimal.ZERO).setScale(3, RoundingMode.HALF_UP);
                InventoryMovement mv = new InventoryMovement();
                mv.setProduct(item.getProduct());
                mv.setInventoryBatch(batch);
                mv.setMovementType(InventoryMovementType.ADJUSTMENT_OUT);
                mv.setQuantity(qty);
                mv.setStockBefore(stockBefore);
                mv.setStockAfter(stockAfter);
                mv.setReferenceType("PURCHASE_RETURN");
                mv.setReferenceId(pr.getId());
                mv.setReason("Purchase return " + pr.getReturnNumber());
                mv.setPerformedBy(actor);
                movementRepository.save(mv);

                inventoryCostService.recordPurchaseReturnReduction(
                        batch, item.getProduct(), pr.getId(), qty, inventoryCostService.resolveEffectiveBatchUnitCost(batch));
            }
        }

        pr.setStatus(PurchaseReturnStatus.COMPLETED);
        pr.setApprovedBy(actor);
        pr.setApprovedAt(Instant.now());
        pr = purchaseReturnRepository.save(pr);

        supplierLedgerService.postPurchaseReturnCredit(
                pr.getSupplier(),
                pr.getPurchaseOrder(),
                pr.getGoodsReceipt(),
                pr.getTotalCreditAmount(),
                pr.getReturnNumber(),
                pr.getReason(),
                actor
        );

        erpAuditService.record(
                actorUserId, "ADMIN", "PURCHASE_RETURNED", "PURCHASE_RETURN", pr.getId(),
                null, Map.of("returnNumber", pr.getReturnNumber(), "creditAmount", pr.getTotalCreditAmount()),
                pr.getReason(), httpRequest
        );

        return toPurchaseReturnDto(pr, items);
    }

    @Transactional(readOnly = true)
    public PagedResponse<ReturnAndOrderExtDtos.PurchaseReturnDto> searchPurchaseReturns(
            Long supplierId, PurchaseReturnStatus status, String search, int page, int size
    ) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50));
        Page<PurchaseReturn> p = purchaseReturnRepository.searchPurchaseReturns(
                supplierId, status, StringUtils.hasText(search) ? search.trim() : null, pageable);
        List<ReturnAndOrderExtDtos.PurchaseReturnDto> dtos = p.getContent().stream()
                .map(pr -> toPurchaseReturnDto(pr, purchaseReturnItemRepository.findByPurchaseReturnIdOrderByIdAsc(pr.getId())))
                .toList();
        return PagedResponse.fromPage(new PageImpl<>(dtos, pageable, p.getTotalElements()));
    }

    private BigDecimal resolveOrderItemUnitCost(Long orderId, Long orderItemId, Product product) {
        return costRecordRepository.findByOrderId(orderId).stream()
                .filter(r -> r.getOrderItem() != null && r.getOrderItem().getId().equals(orderItemId))
                .map(com.freshbulk.entity.InventoryCostRecord::getUnitCost)
                .findFirst()
                .orElse(product.getBasePrice() != null ? product.getBasePrice() : BigDecimal.ZERO);
    }

    private ReturnAndOrderExtDtos.CustomerReturnDto toCustomerReturnDto(CustomerReturn cr, List<CustomerReturnItem> items) {
        return ReturnAndOrderExtDtos.CustomerReturnDto.builder()
                .id(cr.getId())
                .returnNumber(cr.getReturnNumber())
                .orderId(cr.getOrder().getId())
                .orderNumber(cr.getOrder().getOrderNumber())
                .customerId(cr.getCustomer().getId())
                .customerName(cr.getCustomer().getFullName())
                .status(cr.getStatus())
                .reason(cr.getReason())
                .customerNotes(cr.getCustomerNotes())
                .adminNotes(cr.getAdminNotes())
                .rejectionReason(cr.getRejectionReason())
                .supportingImageUrl(cr.getSupportingImageUrl())
                .totalRefundCredit(cr.getTotalRefundCredit())
                .approvedByName(cr.getApprovedBy() != null ? cr.getApprovedBy().getFullName() : null)
                .inspectedByName(cr.getInspectedBy() != null ? cr.getInspectedBy().getFullName() : null)
                .createdAt(cr.getCreatedAt())
                .updatedAt(cr.getUpdatedAt())
                .items(items.stream().map(i -> ReturnAndOrderExtDtos.CustomerReturnItemDto.builder()
                        .id(i.getId())
                        .orderItemId(i.getOrderItem().getId())
                        .productId(i.getProduct().getId())
                        .productName(i.getProduct().getName())
                        .returnedQuantity(i.getReturnedQuantity())
                        .unit(i.getUnit())
                        .unitPriceSnapshot(i.getUnitPriceSnapshot())
                        .lineCreditAmount(i.getLineCreditAmount())
                        .disposition(i.getDisposition())
                        .restoredBatchId(i.getRestoredBatch() != null ? i.getRestoredBatch().getId() : null)
                        .inspectionNotes(i.getInspectionNotes())
                        .build()).toList())
                .build();
    }

    private ReturnAndOrderExtDtos.PurchaseReturnDto toPurchaseReturnDto(PurchaseReturn pr, List<PurchaseReturnItem> items) {
        return ReturnAndOrderExtDtos.PurchaseReturnDto.builder()
                .id(pr.getId())
                .returnNumber(pr.getReturnNumber())
                .supplierId(pr.getSupplier().getId())
                .supplierName(pr.getSupplier().getSupplierName())
                .purchaseOrderId(pr.getPurchaseOrder().getId())
                .poNumber(pr.getPurchaseOrder().getPoNumber())
                .goodsReceiptId(pr.getGoodsReceipt() != null ? pr.getGoodsReceipt().getId() : null)
                .grnNumber(pr.getGoodsReceipt() != null ? pr.getGoodsReceipt().getGrnNumber() : null)
                .status(pr.getStatus())
                .reason(pr.getReason())
                .notes(pr.getNotes())
                .totalCreditAmount(pr.getTotalCreditAmount())
                .createdByName(pr.getCreatedBy() != null ? pr.getCreatedBy().getFullName() : null)
                .approvedByName(pr.getApprovedBy() != null ? pr.getApprovedBy().getFullName() : null)
                .createdAt(pr.getCreatedAt())
                .items(items.stream().map(i -> ReturnAndOrderExtDtos.PurchaseReturnItemDto.builder()
                        .id(i.getId())
                        .goodsReceiptItemId(i.getGoodsReceiptItem().getId())
                        .productId(i.getProduct().getId())
                        .productName(i.getProduct().getName())
                        .returnedQuantity(i.getReturnedQuantity())
                        .unit(i.getUnit())
                        .unitCostSnapshot(i.getUnitCostSnapshot())
                        .lineCreditAmount(i.getLineCreditAmount())
                        .previouslyAccepted(i.isPreviouslyAccepted())
                        .reason(i.getReason())
                        .build()).toList())
                .build();
    }
}
