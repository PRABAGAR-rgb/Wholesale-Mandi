package com.freshbulk.service;

import com.freshbulk.dto.cart.CartDto;
import com.freshbulk.dto.cart.CartItemRequest;
import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.erp.ReturnAndOrderExtDtos;
import com.freshbulk.dto.order.CodPaymentStatusRequest;
import com.freshbulk.dto.order.OrderCancelRequest;
import com.freshbulk.dto.order.OrderDto;
import com.freshbulk.dto.order.OrderFulfillmentDto;
import com.freshbulk.dto.order.OrderItemDto;
import com.freshbulk.dto.order.OrderStatusUpdateRequest;
import com.freshbulk.dto.order.OrderSummaryDto;
import com.freshbulk.dto.order.ReorderResultDto;
import com.freshbulk.entity.CustomerProfile;
import com.freshbulk.entity.InventoryReservation;
import com.freshbulk.entity.InventoryReservationItem;
import com.freshbulk.entity.Order;
import com.freshbulk.entity.OrderFulfillment;
import com.freshbulk.entity.OrderItem;
import com.freshbulk.entity.OrderStatusHistory;
import com.freshbulk.entity.Payment;
import com.freshbulk.entity.Product;
import com.freshbulk.entity.User;
import com.freshbulk.enums.CancellationReason;
import com.freshbulk.enums.DeliveryMethod;
import com.freshbulk.enums.FulfillmentStatus;
import com.freshbulk.enums.NotificationType;
import com.freshbulk.enums.OrderPriority;
import com.freshbulk.enums.OrderStatus;
import com.freshbulk.enums.PaymentMethod;
import com.freshbulk.enums.PaymentStatus;
import com.freshbulk.enums.ReservationStatus;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.ForbiddenActionException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.mapper.OrderMapper;
import com.freshbulk.repository.CustomerProfileRepository;
import com.freshbulk.repository.InventoryReservationItemRepository;
import com.freshbulk.repository.InventoryReservationRepository;
import com.freshbulk.repository.OrderFulfillmentRepository;
import com.freshbulk.repository.OrderItemRepository;
import com.freshbulk.repository.OrderRepository;
import com.freshbulk.repository.OrderStatusHistoryRepository;
import com.freshbulk.repository.PaymentRepository;
import com.freshbulk.repository.ProductRepository;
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
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Customer order history/tracking/cancellation/reorder, Admin platform order management,
 * Supplier fulfillment workflow, and reservation consumption/release coordination.
 */
@Service
@RequiredArgsConstructor
public class OrderService {

    private static final int MAX_PAGE_SIZE = 50;
    private static final Set<OrderStatus> TERMINAL_STATUSES = EnumSet.of(
            OrderStatus.DELIVERED,
            OrderStatus.CANCELLED,
            OrderStatus.REJECTED,
            OrderStatus.EXPIRED
    );

    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED_ADMIN_TRANSITIONS = Map.of(
            OrderStatus.PLACED, EnumSet.of(OrderStatus.CONFIRMED, OrderStatus.CANCELLED, OrderStatus.REJECTED, OrderStatus.EXPIRED),
            OrderStatus.PENDING, EnumSet.of(OrderStatus.CONFIRMED, OrderStatus.CANCELLED, OrderStatus.REJECTED, OrderStatus.EXPIRED),
            OrderStatus.CONFIRMED, EnumSet.of(OrderStatus.PACKED, OrderStatus.READY_FOR_DISPATCH, OrderStatus.DISPATCHED, OrderStatus.CANCELLED, OrderStatus.REJECTED),
            OrderStatus.PROCESSING, EnumSet.of(OrderStatus.PACKED, OrderStatus.READY_FOR_DISPATCH, OrderStatus.DISPATCHED, OrderStatus.CANCELLED, OrderStatus.REJECTED),
            OrderStatus.PACKED, EnumSet.of(OrderStatus.READY_FOR_DISPATCH, OrderStatus.DISPATCHED, OrderStatus.CANCELLED),
            OrderStatus.READY_FOR_DISPATCH, EnumSet.of(OrderStatus.DISPATCHED, OrderStatus.CANCELLED),
            OrderStatus.OUT_FOR_DELIVERY, EnumSet.of(OrderStatus.DELIVERED),
            OrderStatus.DISPATCHED, EnumSet.of(OrderStatus.DELIVERED)
    );

    private static final Map<FulfillmentStatus, Set<FulfillmentStatus>> ALLOWED_SUPPLIER_TRANSITIONS = Map.of(
            FulfillmentStatus.PLACED, EnumSet.of(FulfillmentStatus.CONFIRMED, FulfillmentStatus.REJECTED),
            FulfillmentStatus.CONFIRMED, EnumSet.of(FulfillmentStatus.PACKED, FulfillmentStatus.READY_FOR_DISPATCH, FulfillmentStatus.DISPATCHED, FulfillmentStatus.REJECTED),
            FulfillmentStatus.PACKED, EnumSet.of(FulfillmentStatus.READY_FOR_DISPATCH, FulfillmentStatus.DISPATCHED),
            FulfillmentStatus.READY_FOR_DISPATCH, EnumSet.of(FulfillmentStatus.DISPATCHED)
    );

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderFulfillmentRepository fulfillmentRepository;
    private final OrderStatusHistoryRepository statusHistoryRepository;
    private final PaymentRepository paymentRepository;
    private final InventoryReservationRepository reservationRepository;
    private final InventoryReservationItemRepository reservationItemRepository;
    private final CustomerProfileRepository customerProfileRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final InventoryReservationService inventoryReservationService;
    private final CartService cartService;
    private final CartValidationService cartValidationService;
    private final EmailNotificationService emailNotificationService;
    private final NotificationService notificationService;
    private final CatalogAuditService catalogAuditService;
    private final OrderMapper orderMapper;
    private final InventoryCostService inventoryCostService;
    private final CreditManagementService creditManagementService;
    private final ErpAuditService erpAuditService;

    @Transactional(readOnly = true)
    public PagedResponse<OrderSummaryDto> getCustomerOrders(
            Long customerId,
            OrderStatus status,
            String search,
            Instant fromInstant,
            Instant toInstant,
            int page,
            int size
    ) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
        String cleanSearch = StringUtils.hasText(search) ? search.trim() : null;
        Page<Order> orderPage = orderRepository.searchCustomerOrders(
                customerId, status, cleanSearch, fromInstant, toInstant, pageable);
        return toSummaryPagedResponse(orderPage, pageable);
    }

    @Transactional(readOnly = true)
    public OrderDto getCustomerOrderDetails(Long customerId, String orderNumber) {
        Order order = orderRepository.findByOrderNumberWithDetails(orderNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderNumber));
        if (!order.getCustomer().getId().equals(customerId)) {
            throw new ForbiddenActionException("You are not authorized to view this wholesale order.");
        }
        return loadOrderDto(order, false);
    }

    @Transactional
    public OrderDto cancelOrderByCustomer(
            Long customerId,
            String orderNumber,
            OrderCancelRequest req,
            HttpServletRequest httpRequest
    ) {
        Order order = orderRepository.findByOrderNumberWithDetails(orderNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderNumber));
        if (!order.getCustomer().getId().equals(customerId)) {
            throw new ForbiddenActionException("You are not authorized to cancel this order.");
        }

        Order locked = orderRepository.findByIdForUpdate(order.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));

        if (!OrderMapper.CANCELLABLE_ORDER_STATUSES.contains(locked.getOrderStatus())) {
            throw new BadRequestException("Orders in status " + locked.getOrderStatus()
                    + " can no longer be cancelled.");
        }

        User actor = userRepository.getReferenceById(customerId);
        Instant now = Instant.now();
        OrderStatus previous = locked.getOrderStatus();

        locked.setOrderStatus(OrderStatus.CANCELLED);
        locked.setCancellationReason(req.getReason());
        locked.setCancellationRemarks(trimOrNull(req.getRemarks()));
        locked.setCancelledBy(actor);
        locked.setCancelledAt(now);
        orderRepository.save(locked);

        // Cancel fulfillments & order items
        List<OrderFulfillment> fulfillments = fulfillmentRepository.findByOrderIdOrderByIdAsc(locked.getId());
        for (OrderFulfillment f : fulfillments) {
            if (f.getFulfillmentStatus() != FulfillmentStatus.DISPATCHED
                    && f.getFulfillmentStatus() != FulfillmentStatus.DELIVERED
                    && f.getFulfillmentStatus() != FulfillmentStatus.CANCELLED) {
                f.setFulfillmentStatus(FulfillmentStatus.CANCELLED);
                f.setCancelledAt(now);
                fulfillmentRepository.save(f);
            }
        }
        List<OrderItem> items = orderItemRepository.findByOrderIdOrderByIdAsc(locked.getId());
        for (OrderItem oi : items) {
            if (oi.getFulfillmentStatus() != FulfillmentStatus.DISPATCHED
                    && oi.getFulfillmentStatus() != FulfillmentStatus.DELIVERED) {
                oi.setFulfillmentStatus(FulfillmentStatus.CANCELLED);
                orderItemRepository.save(oi);
            }
        }

        releaseAllOrderReservations(locked.getId(), "ORDER_CANCELLED_BY_CUSTOMER", customerId, false);
        cancelPendingCodPayments(locked, "Order cancelled by customer before dispatch.");
        if (locked.getPaymentMethod() == PaymentMethod.CREDIT) {
            creditManagementService.releaseCommitmentOnCancel(locked);
        }

        recordStatusHistory(
                locked,
                previous,
                OrderStatus.CANCELLED,
                actor,
                null,
                "CUSTOMER",
                req.getReason().name(),
                "Your order was cancelled and all reserved wholesale inventory was released.",
                trimOrNull(req.getRemarks()),
                false
        );

        catalogAuditService.record(
                customerId,
                "ORDER_CANCELLED_BY_CUSTOMER",
                "ORDER",
                locked.getId(),
                Map.of("orderStatus", previous.name()),
                Map.of("orderStatus", OrderStatus.CANCELLED.name(), "reason", req.getReason().name()),
                req.getRemarks(),
                httpRequest
        );

        String reasonText = req.getReason().name()
                + (StringUtils.hasText(req.getRemarks()) ? " - " + req.getRemarks().trim() : "");
        emailNotificationService.queueOrderCancelledEmail(locked.getCustomer(), locked.getId(), locked.getOrderNumber(), reasonText);
        notificationService.notifyUser(
                locked.getCustomer(),
                "Order Cancelled: " + locked.getOrderNumber(),
                "Order " + locked.getOrderNumber() + " has been cancelled.",
                NotificationType.ORDER_UPDATE,
                "ORDER",
                locked.getId()
        );
        notificationService.notifyAdmins(
                "Order Cancelled by Customer: " + locked.getOrderNumber(),
                locked.getCustomer().getFullName() + " cancelled order " + locked.getOrderNumber() + " (" + reasonText + ").",
                NotificationType.ORDER_UPDATE,
                "ORDER",
                locked.getId()
        );
        for (OrderFulfillment f : fulfillments) {
            notificationService.notifyUser(
                    f.getSupplier().getUser(),
                    "Fulfillment Cancelled: " + f.getFulfillmentNumber(),
                    "Order " + locked.getOrderNumber() + " was cancelled by the customer. Reserved stock released.",
                    NotificationType.ORDER_UPDATE,
                    "ORDER_FULFILLMENT",
                    f.getId()
            );
        }

        return loadOrderDto(locked, false);
    }

    @Transactional
    public ReorderResultDto reorderToCart(Long customerId, String orderNumber) {
        Order order = orderRepository.findByOrderNumberWithDetails(orderNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderNumber));
        if (!order.getCustomer().getId().equals(customerId)) {
            throw new ForbiddenActionException("You can only reorder from your own orders.");
        }

        List<OrderItem> historicalItems = orderItemRepository.findByOrderIdOrderByIdAsc(order.getId());
        int addedCount = 0;
        int adjustedCount = 0;
        int skippedCount = 0;
        List<String> messages = new ArrayList<>();

        for (OrderItem oldItem : historicalItems) {
            Product currentProduct = productRepository.findByIdWithDetails(oldItem.getProduct().getId()).orElse(null);
            if (currentProduct == null || !cartValidationService.isProductOrderable(currentProduct)) {
                skippedCount++;
                messages.add(oldItem.getProductNameSnapshot() + " is no longer active or available.");
                continue;
            }

            BigDecimal availableStock = cartValidationService.getCurrentSellableStock(currentProduct.getId());
            if (availableStock.compareTo(currentProduct.getMinimumOrderQuantity()) < 0) {
                skippedCount++;
                messages.add(currentProduct.getName() + " does not have enough sellable stock for MOQ ("
                        + currentProduct.getMinimumOrderQuantity().stripTrailingZeros().toPlainString() + " " + currentProduct.getBaseUnit() + ").");
                continue;
            }

            BigDecimal desiredQty = oldItem.getQuantity().setScale(3, RoundingMode.HALF_UP);
            BigDecimal targetQty = adjustQuantityToValidWholesaleStep(currentProduct, desiredQty, availableStock);
            if (targetQty == null) {
                skippedCount++;
                messages.add("Could not align " + currentProduct.getName() + " to valid stock or increment rules.");
                continue;
            }

            CartItemRequest req = new CartItemRequest();
            req.setProductId(currentProduct.getId());
            req.setQuantity(targetQty);
            req.setSellingUnit(currentProduct.getBaseUnit());
            try {
                cartService.addItem(customerId, req);
                if (targetQty.compareTo(desiredQty) != 0) {
                    adjustedCount++;
                    messages.add(currentProduct.getName() + " quantity adjusted from "
                            + desiredQty.stripTrailingZeros().toPlainString() + " to "
                            + targetQty.stripTrailingZeros().toPlainString() + " " + currentProduct.getBaseUnit() + " based on live stock/MOQ.");
                } else {
                    addedCount++;
                }
            } catch (BadRequestException ex) {
                skippedCount++;
                messages.add(currentProduct.getName() + ": " + ex.getMessage());
            }
        }

        CartDto updatedCart = cartService.getMyCart(customerId);
        return ReorderResultDto.builder()
                .sourceOrderNumber(order.getOrderNumber())
                .addedCount(addedCount)
                .adjustedCount(adjustedCount)
                .skippedCount(skippedCount)
                .messages(messages)
                .cart(updatedCart)
                .build();
    }

    @Transactional(readOnly = true)
    public PagedResponse<OrderSummaryDto> searchAdminOrders(
            OrderStatus status,
            PaymentStatus paymentStatus,
            DeliveryMethod deliveryMethod,
            String search,
            Instant fromInstant,
            Instant toInstant,
            int page,
            int size
    ) {
        return searchAdminOrdersAdvanced(status, paymentStatus, deliveryMethod, null, null, null, null, false, search, fromInstant, toInstant, page, size);
    }

    @Transactional(readOnly = true)
    public PagedResponse<OrderSummaryDto> searchAdminOrdersAdvanced(
            OrderStatus status,
            PaymentStatus paymentStatus,
            DeliveryMethod deliveryMethod,
            Long customerId,
            Long supplierId,
            OrderPriority priority,
            Boolean issueFlag,
            boolean delayedOnly,
            String search,
            Instant fromInstant,
            Instant toInstant,
            int page,
            int size
    ) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
        String cleanSearch = StringUtils.hasText(search) ? search.trim() : null;
        Page<Order> orderPage = orderRepository.searchAdminOrdersAdvanced(
                status, paymentStatus, deliveryMethod, customerId, supplierId, priority, issueFlag,
                delayedOnly, Instant.now(), cleanSearch, fromInstant, toInstant, pageable);
        return toSummaryPagedResponse(orderPage, pageable);
    }

    @Transactional
    public OrderDto updateAdminOrderMetadata(
            Long orderId,
            ReturnAndOrderExtDtos.AdminOrderExtUpdateRequest req,
            Long adminUserId,
            HttpServletRequest httpRequest
    ) {
        Order locked = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));
        User admin = userRepository.findById(adminUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated admin not found"));

        if (req.getPriority() != null) locked.setPriority(req.getPriority());
        if (req.getFulfillmentDeadline() != null) locked.setFulfillmentDeadline(req.getFulfillmentDeadline());
        if (req.getInternalNotes() != null) locked.setInternalNotes(trimOrNull(req.getInternalNotes()));
        if (req.getCustomerNotes() != null) locked.setCustomerNotes(trimOrNull(req.getCustomerNotes()));
        if (req.getIssueFlag() != null) locked.setIssueFlag(req.getIssueFlag());
        if (req.getIssueSummary() != null) locked.setIssueSummary(trimOrNull(req.getIssueSummary()));
        if (req.getAmendmentNotes() != null) locked.setAmendmentNotes(trimOrNull(req.getAmendmentNotes()));
        locked = orderRepository.save(locked);

        erpAuditService.record(
                adminUserId, "ADMIN", "ORDER_METADATA_UPDATED", "ORDER", locked.getId(),
                null, Map.of("priority", locked.getPriority().name(), "issueFlag", locked.isIssueFlag()),
                req.getAmendmentNotes(), httpRequest
        );
        return loadOrderDto(locked, true);
    }

    @Transactional
    public List<OrderDto> bulkUpdateOrderStatus(
            ReturnAndOrderExtDtos.BulkOrderActionRequest req,
            Long adminUserId,
            HttpServletRequest httpRequest
    ) {
        List<OrderDto> updated = new ArrayList<>();
        for (Long orderId : req.getOrderIds()) {
            OrderStatusUpdateRequest itemReq = new OrderStatusUpdateRequest();
            itemReq.setTargetStatus(req.getTargetStatus());
            itemReq.setRemarks(req.getRemarks());
            updated.add(updateOrderStatusByAdmin(orderId, itemReq, adminUserId, httpRequest));
        }
        return updated;
    }

    @Transactional(readOnly = true)
    public String exportOrdersCsvAdvanced(
            OrderStatus status,
            PaymentStatus paymentStatus,
            DeliveryMethod deliveryMethod,
            Long customerId,
            Long supplierId,
            OrderPriority priority,
            Boolean issueFlag,
            boolean delayedOnly,
            String search,
            Instant fromInstant,
            Instant toInstant
    ) {
        PagedResponse<OrderSummaryDto> page = searchAdminOrdersAdvanced(
                status, paymentStatus, deliveryMethod, customerId, supplierId, priority, issueFlag,
                delayedOnly, search, fromInstant, toInstant, 0, 1000);
        StringBuilder sb = new StringBuilder();
        sb.append("OrderNumber,CustomerName,CustomerEmail,OrderStatus,PaymentMethod,PaymentStatus,Priority,TotalAmount,Delayed,PlacedAt\n");
        for (OrderSummaryDto o : page.getContent()) {
            sb.append(com.freshbulk.util.CsvSanitizer.escapeCsvCell(o.getOrderNumber())).append(',')
              .append(com.freshbulk.util.CsvSanitizer.escapeCsvCell(o.getCustomerName())).append(',')
              .append(com.freshbulk.util.CsvSanitizer.escapeCsvCell(o.getCustomerEmail())).append(',')
              .append(com.freshbulk.util.CsvSanitizer.escapeCsvCell(o.getOrderStatus())).append(',')
              .append(com.freshbulk.util.CsvSanitizer.escapeCsvCell(o.getPaymentMethod())).append(',')
              .append(com.freshbulk.util.CsvSanitizer.escapeCsvCell(o.getPaymentStatus())).append(',')
              .append(com.freshbulk.util.CsvSanitizer.escapeCsvCell(o.getPriority())).append(',')
              .append(com.freshbulk.util.CsvSanitizer.escapeCsvCell(o.getTotalAmount())).append(',')
              .append(com.freshbulk.util.CsvSanitizer.escapeCsvCell(o.isDelayed())).append(',')
              .append(com.freshbulk.util.CsvSanitizer.escapeCsvCell(o.getPlacedAt())).append('\n');
        }
        return sb.toString();
    }

    @Transactional(readOnly = true)
    public OrderDto getAdminOrderDetails(Long orderId) {
        Order order = orderRepository.findByIdWithDetails(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));
        return loadOrderDto(order, true);
    }

    @Transactional
    public OrderDto updateOrderStatusByAdmin(
            Long orderId,
            OrderStatusUpdateRequest req,
            Long adminUserId,
            HttpServletRequest httpRequest
    ) {
        Order locked = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));
        OrderStatus previous = locked.getOrderStatus();
        OrderStatus target = req.getTargetStatus();

        if (TERMINAL_STATUSES.contains(previous)) {
            throw new BadRequestException("Order is already in terminal status " + previous);
        }
        Set<OrderStatus> allowed = ALLOWED_ADMIN_TRANSITIONS.getOrDefault(previous, EnumSet.noneOf(OrderStatus.class));
        if (!allowed.contains(target)) {
            throw new BadRequestException("Invalid order transition from " + previous + " to " + target);
        }

        User admin = userRepository.findById(adminUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated admin not found"));
        Instant now = Instant.now();

        locked.setOrderStatus(target);
        applyOrderTimestamps(locked, target, now, admin);
        orderRepository.save(locked);

        List<OrderFulfillment> fulfillments = fulfillmentRepository.findByOrderIdOrderByIdAsc(locked.getId());
        FulfillmentStatus targetFulfillmentStatus = mapOrderToFulfillmentStatus(target);
        for (OrderFulfillment f : fulfillments) {
            if (!isTerminalFulfillmentStatus(f.getFulfillmentStatus())) {
                f.setFulfillmentStatus(targetFulfillmentStatus);
                applyFulfillmentTimestamps(f, targetFulfillmentStatus, now);
                fulfillmentRepository.save(f);
            }
        }
        for (OrderItem oi : orderItemRepository.findByOrderIdOrderByIdAsc(locked.getId())) {
            if (!isTerminalFulfillmentStatus(oi.getFulfillmentStatus())) {
                oi.setFulfillmentStatus(targetFulfillmentStatus);
                orderItemRepository.save(oi);
            }
        }

        if (target == OrderStatus.DISPATCHED) {
            consumeRemainingOrderReservations(locked.getId(), adminUserId);
        } else if (target == OrderStatus.DELIVERED) {
            consumeRemainingOrderReservations(locked.getId(), adminUserId);
            if (locked.getPaymentMethod() == PaymentMethod.CREDIT) {
                creditManagementService.recognizeReceivableOnFulfillment(locked, admin);
            }
        } else if (target == OrderStatus.CANCELLED || target == OrderStatus.REJECTED || target == OrderStatus.EXPIRED) {
            if (target == OrderStatus.CANCELLED) {
                locked.setCancellationReason(CancellationReason.OTHER);
                locked.setCancellationRemarks(trimOrNull(req.getRemarks()));
                orderRepository.save(locked);
            }
            releaseAllOrderReservations(locked.getId(), "ADMIN_ORDER_" + target.name(), adminUserId, target == OrderStatus.EXPIRED);
            cancelPendingCodPayments(locked, "Order marked " + target.name() + " by administrator.");
            if (locked.getPaymentMethod() == PaymentMethod.CREDIT) {
                creditManagementService.releaseCommitmentOnCancel(locked);
            }
        }

        String visibleMsg = StringUtils.hasText(req.getCustomerVisibleMessage())
                ? req.getCustomerVisibleMessage().trim()
                : defaultCustomerMessageForStatus(target);
        recordStatusHistory(
                locked,
                previous,
                target,
                admin,
                null,
                "ADMIN",
                "ADMIN_STATUS_UPDATE",
                visibleMsg,
                trimOrNull(req.getRemarks()),
                req.isInternalNote()
        );

        catalogAuditService.record(
                adminUserId,
                "ORDER_STATUS_UPDATED",
                "ORDER",
                locked.getId(),
                Map.of("orderStatus", previous.name()),
                Map.of("orderStatus", target.name()),
                req.getRemarks(),
                httpRequest
        );

        notifyCustomerOfOrderProgress(locked, target, visibleMsg);
        return loadOrderDto(locked, true);
    }

    @Transactional
    public OrderDto updateCodPaymentStatus(
            Long orderId,
            CodPaymentStatusRequest req,
            Long adminUserId,
            HttpServletRequest httpRequest
    ) {
        Order locked = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));
        if (locked.getPaymentMethod() != PaymentMethod.CASH_ON_DELIVERY) {
            throw new BadRequestException("COD collection update is only valid for Cash on Delivery orders.");
        }
        User admin = userRepository.findById(adminUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated admin not found"));

        PaymentStatus previousPaymentStatus = locked.getPaymentStatus();
        PaymentStatus target = req.getPaymentStatus();
        if (target != PaymentStatus.COLLECTED && target != PaymentStatus.PAID
                && target != PaymentStatus.PENDING && target != PaymentStatus.CANCELLED) {
            throw new BadRequestException("Unsupported COD payment status: " + target);
        }

        Instant now = Instant.now();
        locked.setPaymentStatus(target);
        orderRepository.save(locked);

        List<Payment> payments = paymentRepository.findByOrderIdOrderByCreatedAtDesc(locked.getId());
        for (Payment p : payments) {
            p.setPaymentStatus(target);
            if (target == PaymentStatus.COLLECTED || target == PaymentStatus.PAID) {
                p.setCollectedAt(now);
                p.setPaidAt(now);
                p.setCollectedBy(admin);
            }
            if (StringUtils.hasText(req.getRemarks())) {
                p.setRemarks(req.getRemarks().trim());
            }
            paymentRepository.save(p);
        }

        recordStatusHistory(
                locked,
                locked.getOrderStatus(),
                locked.getOrderStatus(),
                admin,
                null,
                "ADMIN",
                "COD_PAYMENT_" + target.name(),
                "Cash on Delivery payment status updated to " + target.name() + ".",
                req.getRemarks(),
                false
        );

        catalogAuditService.record(
                adminUserId,
                "ORDER_PAYMENT_STATUS_UPDATED",
                "ORDER",
                locked.getId(),
                Map.of("paymentStatus", previousPaymentStatus.name()),
                Map.of("paymentStatus", target.name()),
                req.getRemarks(),
                httpRequest
        );

        notificationService.notifyUser(
                locked.getCustomer(),
                "COD Payment Updated: " + locked.getOrderNumber(),
                "Cash on Delivery status for order " + locked.getOrderNumber() + " is now " + target.name() + ".",
                NotificationType.PAYMENT_UPDATE,
                "ORDER",
                locked.getId()
        );

        return loadOrderDto(locked, true);
    }

    @Transactional(readOnly = true)
    public PagedResponse<OrderFulfillmentDto> getSupplierOrders(
            Long supplierId,
            FulfillmentStatus status,
            String search,
            int page,
            int size
    ) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
        String cleanSearch = StringUtils.hasText(search) ? search.trim() : null;
        Page<OrderFulfillment> fulfillmentPage =
                fulfillmentRepository.searchSupplierFulfillments(supplierId, status, cleanSearch, pageable);

        List<OrderFulfillmentDto> content = fulfillmentPage.getContent().stream()
                .map(f -> {
                    List<OrderItemDto> items = orderItemRepository.findByFulfillmentIdOrderByIdAsc(f.getId())
                            .stream().map(orderMapper::toItemDto).toList();
                    return orderMapper.toFulfillmentDto(f, items);
                })
                .toList();
        return PagedResponse.fromPage(new PageImpl<>(content, pageable, fulfillmentPage.getTotalElements()));
    }

    @Transactional(readOnly = true)
    public OrderFulfillmentDto getSupplierOrderDetails(Long supplierId, Long fulfillmentId) {
        OrderFulfillment fulfillment = fulfillmentRepository.findByIdAndSupplierId(fulfillmentId, supplierId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier fulfillment not found"));
        List<OrderItemDto> items = orderItemRepository.findByFulfillmentIdOrderByIdAsc(fulfillment.getId())
                .stream().map(orderMapper::toItemDto).toList();
        return orderMapper.toFulfillmentDto(fulfillment, items);
    }

    @Transactional
    public OrderFulfillmentDto updateSupplierFulfillmentStatus(
            Long supplierId,
            Long supplierUserId,
            Long fulfillmentId,
            FulfillmentStatus targetStatus,
            String remarks,
            HttpServletRequest httpRequest
    ) {
        OrderFulfillment fulfillment = fulfillmentRepository.findByIdAndSupplierId(fulfillmentId, supplierId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier fulfillment not found"));
        Order lockedOrder = orderRepository.findByIdForUpdate(fulfillment.getOrder().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Parent order not found"));

        FulfillmentStatus previous = fulfillment.getFulfillmentStatus();
        Set<FulfillmentStatus> allowed = ALLOWED_SUPPLIER_TRANSITIONS
                .getOrDefault(previous, EnumSet.noneOf(FulfillmentStatus.class));
        if (!allowed.contains(targetStatus)) {
            throw new BadRequestException("Invalid fulfillment transition from " + previous + " to " + targetStatus);
        }

        User actor = userRepository.getReferenceById(supplierUserId);
        Instant now = Instant.now();

        fulfillment.setFulfillmentStatus(targetStatus);
        if (StringUtils.hasText(remarks)) {
            fulfillment.setSupplierNotes(remarks.trim());
        }
        applyFulfillmentTimestamps(fulfillment, targetStatus, now);
        fulfillmentRepository.save(fulfillment);

        for (OrderItem oi : orderItemRepository.findByFulfillmentIdOrderByIdAsc(fulfillment.getId())) {
            oi.setFulfillmentStatus(targetStatus);
            orderItemRepository.save(oi);
        }

        if (targetStatus == FulfillmentStatus.DISPATCHED) {
            consumeSupplierOrderReservations(lockedOrder.getId(), supplierId, supplierUserId);
        } else if (targetStatus == FulfillmentStatus.REJECTED) {
            releaseSupplierOrderReservations(lockedOrder.getId(), supplierId, "SUPPLIER_REJECTED", supplierUserId);
        }

        // Recompute aggregate parent order status consistently
        OrderStatus oldParentStatus = lockedOrder.getOrderStatus();
        OrderStatus nextParentStatus = recomputeParentOrderStatus(lockedOrder.getId(), oldParentStatus);
        if (nextParentStatus != oldParentStatus) {
            lockedOrder.setOrderStatus(nextParentStatus);
            applyOrderTimestamps(lockedOrder, nextParentStatus, now, actor);
            orderRepository.save(lockedOrder);
            if (nextParentStatus == OrderStatus.DELIVERED && lockedOrder.getPaymentMethod() == PaymentMethod.CREDIT) {
                creditManagementService.recognizeReceivableOnFulfillment(lockedOrder, actor);
            }
            if (nextParentStatus == OrderStatus.REJECTED || nextParentStatus == OrderStatus.CANCELLED) {
                cancelPendingCodPayments(lockedOrder, "All supplier fulfillments were rejected.");
                if (lockedOrder.getPaymentMethod() == PaymentMethod.CREDIT) {
                    creditManagementService.releaseCommitmentOnCancel(lockedOrder);
                }
            }
            notifyCustomerOfOrderProgress(lockedOrder, nextParentStatus, defaultCustomerMessageForStatus(nextParentStatus));
        }

        recordStatusHistory(
                lockedOrder,
                oldParentStatus,
                nextParentStatus,
                actor,
                fulfillment,
                "SUPPLIER",
                "FULFILLMENT_" + targetStatus.name(),
                "Supplier " + fulfillment.getSupplier().getSupplierName()
                        + " updated fulfillment " + fulfillment.getFulfillmentNumber()
                        + " to " + targetStatus.name() + ".",
                trimOrNull(remarks),
                false
        );

        catalogAuditService.record(
                supplierUserId,
                "SUPPLIER_FULFILLMENT_UPDATED",
                "ORDER_FULFILLMENT",
                fulfillment.getId(),
                Map.of("fulfillmentStatus", previous.name()),
                Map.of("fulfillmentStatus", targetStatus.name(), "orderStatus", nextParentStatus.name()),
                remarks,
                httpRequest
        );

        return getSupplierOrderDetails(supplierId, fulfillmentId);
    }

    @Transactional
    public void expirePlacedOrder(Long orderId) {
        Order locked = orderRepository.findByIdForUpdate(orderId).orElse(null);
        if (locked == null || (locked.getOrderStatus() != OrderStatus.PLACED && locked.getOrderStatus() != OrderStatus.PENDING)) {
            return;
        }
        OrderStatus previous = locked.getOrderStatus();
        Instant now = Instant.now();
        locked.setOrderStatus(OrderStatus.EXPIRED);
        locked.setExpiredAt(now);
        orderRepository.save(locked);

        for (OrderFulfillment f : fulfillmentRepository.findByOrderIdOrderByIdAsc(locked.getId())) {
            if (!isTerminalFulfillmentStatus(f.getFulfillmentStatus())) {
                f.setFulfillmentStatus(FulfillmentStatus.EXPIRED);
                fulfillmentRepository.save(f);
            }
        }
        for (OrderItem oi : orderItemRepository.findByOrderIdOrderByIdAsc(locked.getId())) {
            if (!isTerminalFulfillmentStatus(oi.getFulfillmentStatus())) {
                oi.setFulfillmentStatus(FulfillmentStatus.EXPIRED);
                orderItemRepository.save(oi);
            }
        }

        releaseAllOrderReservations(locked.getId(), "RESERVATION_TIMEOUT_EXPIRED", null, true);
        cancelPendingCodPayments(locked, "Order reservation expired after unconfirmed timeout.");
        if (locked.getPaymentMethod() == PaymentMethod.CREDIT) {
            creditManagementService.releaseCommitmentOnCancel(locked);
        }

        recordStatusHistory(
                locked,
                previous,
                OrderStatus.EXPIRED,
                null,
                null,
                "SYSTEM",
                "RESERVATION_EXPIRED",
                "Order reservation expired automatically because it was not confirmed within the validity window.",
                "Auto-expired by ReservationExpiryScheduler",
                false
        );

        notificationService.notifyUser(
                locked.getCustomer(),
                "Order Reservation Expired: " + locked.getOrderNumber(),
                "Order " + locked.getOrderNumber() + " expired before confirmation. Reserved stock was released.",
                NotificationType.ORDER_UPDATE,
                "ORDER",
                locked.getId()
        );
    }

    private void consumeRemainingOrderReservations(Long orderId, Long actorUserId) {
        InventoryReservation reservation = reservationRepository.findByOrderId(orderId).orElse(null);
        if (reservation == null) {
            return;
        }
        Order order = reservation.getOrder();
        BigDecimal addedCogs = BigDecimal.ZERO;
        List<InventoryReservationItem> reservedItems = reservationItemRepository.findReservedByOrderId(orderId);
        for (InventoryReservationItem iri : reservedItems) {
            BigDecimal qtyToConsume = iri.getReservedQuantity().subtract(iri.getConsumedQuantity()).subtract(iri.getReleasedQuantity());
            if (qtyToConsume.compareTo(BigDecimal.ZERO) > 0) {
                inventoryReservationService.consumeReservedStock(
                        iri.getInventoryBatch().getId(),
                        qtyToConsume,
                        "ORDER",
                        orderId,
                        actorUserId
                );
                addedCogs = addedCogs.add(inventoryCostService.recordCogsConsumption(
                        iri.getInventoryBatch(), order, iri.getOrderItem(), qtyToConsume));
                iri.setConsumedQuantity(iri.getConsumedQuantity().add(qtyToConsume));
                iri.setItemStatus("CONSUMED");
            }
        }
        if (addedCogs.compareTo(BigDecimal.ZERO) > 0) {
            order.setCogsAmount((order.getCogsAmount() != null ? order.getCogsAmount() : BigDecimal.ZERO).add(addedCogs));
            orderRepository.save(order);
        }
        reservation.setReservationStatus(ReservationStatus.CONSUMED);
        reservation.setConsumedAt(Instant.now());
        reservationRepository.save(reservation);
    }

    private void consumeSupplierOrderReservations(Long orderId, Long supplierId, Long actorUserId) {
        InventoryReservation reservation = reservationRepository.findByOrderId(orderId).orElse(null);
        if (reservation == null) {
            return;
        }
        Order order = reservation.getOrder();
        BigDecimal addedCogs = BigDecimal.ZERO;
        List<InventoryReservationItem> items = reservationItemRepository.findReservedByOrderIdAndSupplierId(orderId, supplierId);
        for (InventoryReservationItem iri : items) {
            BigDecimal qtyToConsume = iri.getReservedQuantity().subtract(iri.getConsumedQuantity()).subtract(iri.getReleasedQuantity());
            if (qtyToConsume.compareTo(BigDecimal.ZERO) > 0) {
                inventoryReservationService.consumeReservedStock(
                        iri.getInventoryBatch().getId(),
                        qtyToConsume,
                        "ORDER",
                        orderId,
                        actorUserId
                );
                addedCogs = addedCogs.add(inventoryCostService.recordCogsConsumption(
                        iri.getInventoryBatch(), order, iri.getOrderItem(), qtyToConsume));
                iri.setConsumedQuantity(iri.getConsumedQuantity().add(qtyToConsume));
                iri.setItemStatus("CONSUMED");
            }
        }
        if (addedCogs.compareTo(BigDecimal.ZERO) > 0) {
            order.setCogsAmount((order.getCogsAmount() != null ? order.getCogsAmount() : BigDecimal.ZERO).add(addedCogs));
            orderRepository.save(order);
        }
        refreshAggregateReservationStatus(reservation);
    }

    private void releaseSupplierOrderReservations(Long orderId, Long supplierId, String reason, Long actorUserId) {
        InventoryReservation reservation = reservationRepository.findByOrderId(orderId).orElse(null);
        if (reservation == null) {
            return;
        }
        List<InventoryReservationItem> items = reservationItemRepository.findReservedByOrderIdAndSupplierId(orderId, supplierId);
        for (InventoryReservationItem iri : items) {
            BigDecimal qtyToRelease = iri.getReservedQuantity().subtract(iri.getConsumedQuantity()).subtract(iri.getReleasedQuantity());
            if (qtyToRelease.compareTo(BigDecimal.ZERO) > 0) {
                inventoryReservationService.releaseReservation(
                        iri.getInventoryBatch().getId(),
                        qtyToRelease,
                        "ORDER",
                        orderId,
                        actorUserId
                );
                iri.setReleasedQuantity(iri.getReleasedQuantity().add(qtyToRelease));
                iri.setItemStatus("RELEASED");
            }
        }
        reservation.setReleaseReason(reason);
        refreshAggregateReservationStatus(reservation);
    }

    private void releaseAllOrderReservations(Long orderId, String reason, Long actorUserId, boolean expired) {
        InventoryReservation reservation = reservationRepository.findByOrderId(orderId).orElse(null);
        if (reservation == null) {
            return;
        }
        List<InventoryReservationItem> reservedItems = reservationItemRepository.findReservedByOrderId(orderId);
        for (InventoryReservationItem iri : reservedItems) {
            BigDecimal qtyToRelease = iri.getReservedQuantity().subtract(iri.getConsumedQuantity()).subtract(iri.getReleasedQuantity());
            if (qtyToRelease.compareTo(BigDecimal.ZERO) > 0) {
                inventoryReservationService.releaseReservation(
                        iri.getInventoryBatch().getId(),
                        qtyToRelease,
                        "ORDER",
                        orderId,
                        actorUserId
                );
                iri.setReleasedQuantity(iri.getReleasedQuantity().add(qtyToRelease));
                iri.setItemStatus(expired ? "EXPIRED" : "RELEASED");
            }
        }
        reservation.setReservationStatus(expired ? ReservationStatus.EXPIRED : ReservationStatus.RELEASED);
        reservation.setReleasedAt(Instant.now());
        reservation.setReleaseReason(reason);
        reservationRepository.save(reservation);
    }

    private void refreshAggregateReservationStatus(InventoryReservation reservation) {
        List<InventoryReservationItem> all = reservationItemRepository.findByReservationId(reservation.getId());
        boolean anyReserved = all.stream().anyMatch(i -> "RESERVED".equals(i.getItemStatus()));
        boolean anyConsumed = all.stream().anyMatch(i -> "CONSUMED".equals(i.getItemStatus()));
        if (!anyReserved && anyConsumed) {
            reservation.setReservationStatus(ReservationStatus.CONSUMED);
            reservation.setConsumedAt(Instant.now());
        } else if (anyReserved && anyConsumed) {
            reservation.setReservationStatus(ReservationStatus.PARTIALLY_CONSUMED);
        } else if (!anyReserved) {
            reservation.setReservationStatus(ReservationStatus.RELEASED);
            reservation.setReleasedAt(Instant.now());
        }
        reservationRepository.save(reservation);
    }

    private OrderStatus recomputeParentOrderStatus(Long orderId, OrderStatus currentStatus) {
        List<OrderFulfillment> all = fulfillmentRepository.findByOrderIdOrderByIdAsc(orderId);
        if (all.isEmpty()) {
            return currentStatus;
        }
        List<OrderFulfillment> active = all.stream()
                .filter(f -> f.getFulfillmentStatus() != FulfillmentStatus.CANCELLED
                        && f.getFulfillmentStatus() != FulfillmentStatus.REJECTED
                        && f.getFulfillmentStatus() != FulfillmentStatus.EXPIRED)
                .toList();
        if (active.isEmpty()) {
            boolean anyCancelled = all.stream().anyMatch(f -> f.getFulfillmentStatus() == FulfillmentStatus.CANCELLED);
            return anyCancelled ? OrderStatus.CANCELLED : OrderStatus.REJECTED;
        }
        if (active.stream().allMatch(f -> f.getFulfillmentStatus() == FulfillmentStatus.DELIVERED)) {
            return OrderStatus.DELIVERED;
        }
        if (active.stream().allMatch(f -> f.getFulfillmentStatus() == FulfillmentStatus.DISPATCHED
                || f.getFulfillmentStatus() == FulfillmentStatus.DELIVERED)) {
            return OrderStatus.DISPATCHED;
        }
        if (active.stream().allMatch(f -> f.getFulfillmentStatus() == FulfillmentStatus.READY_FOR_DISPATCH
                || f.getFulfillmentStatus() == FulfillmentStatus.DISPATCHED
                || f.getFulfillmentStatus() == FulfillmentStatus.DELIVERED)) {
            return OrderStatus.READY_FOR_DISPATCH;
        }
        if (active.stream().allMatch(f -> f.getFulfillmentStatus() == FulfillmentStatus.PACKED
                || f.getFulfillmentStatus() == FulfillmentStatus.READY_FOR_DISPATCH
                || f.getFulfillmentStatus() == FulfillmentStatus.DISPATCHED
                || f.getFulfillmentStatus() == FulfillmentStatus.DELIVERED)) {
            return OrderStatus.PACKED;
        }
        if (active.stream().anyMatch(f -> f.getFulfillmentStatus() != FulfillmentStatus.PLACED)) {
            return OrderStatus.CONFIRMED;
        }
        return OrderStatus.PLACED;
    }

    private BigDecimal adjustQuantityToValidWholesaleStep(Product product, BigDecimal desired, BigDecimal stock) {
        BigDecimal moq = product.getMinimumOrderQuantity().setScale(3, RoundingMode.HALF_UP);
        BigDecimal inc = product.getQuantityIncrement().setScale(3, RoundingMode.HALF_UP);
        BigDecimal candidate = desired.min(stock).max(moq);
        if (candidate.compareTo(stock) > 0) {
            return null;
        }
        BigDecimal steps = candidate.subtract(moq).divide(inc, 0, RoundingMode.FLOOR);
        BigDecimal aligned = moq.add(steps.multiply(inc)).setScale(3, RoundingMode.HALF_UP);
        if (aligned.compareTo(moq) < 0 || aligned.compareTo(stock) > 0) {
            return null;
        }
        return aligned;
    }

    private PagedResponse<OrderSummaryDto> toSummaryPagedResponse(Page<Order> orderPage, Pageable pageable) {
        List<Order> orders = orderPage.getContent();
        if (orders.isEmpty()) {
            return PagedResponse.fromPage(new PageImpl<>(List.of(), pageable, 0));
        }
        Map<Long, Integer> countMap = new HashMap<>();
        Map<Long, Instant> resExpiryMap = new HashMap<>();
        for (Order o : orders) {
            countMap.put(o.getId(), orderItemRepository.findByOrderId(o.getId()).size());
            reservationRepository.findByOrderId(o.getId())
                    .ifPresent(r -> resExpiryMap.put(o.getId(), r.getExpiresAt()));
        }
        List<OrderSummaryDto> dtos = orders.stream()
                .map(o -> orderMapper.toSummaryDto(o, countMap.getOrDefault(o.getId(), 0), resExpiryMap.get(o.getId())))
                .toList();
        return PagedResponse.fromPage(new PageImpl<>(dtos, pageable, orderPage.getTotalElements()));
    }

    private OrderDto loadOrderDto(Order order, boolean includeInternal) {
        CustomerProfile cp = customerProfileRepository.findByUserId(order.getCustomer().getId()).orElse(null);
        InventoryReservation reservation = reservationRepository.findByOrderId(order.getId()).orElse(null);
        List<OrderItem> items = orderItemRepository.findByOrderIdOrderByIdAsc(order.getId());
        List<OrderFulfillment> fulfillments = fulfillmentRepository.findByOrderIdOrderByIdAsc(order.getId());
        List<OrderStatusHistory> history = includeInternal
                ? statusHistoryRepository.findByOrderIdOrderByCreatedAtAsc(order.getId())
                : statusHistoryRepository.findByOrderIdAndInternalFalseOrderByCreatedAtAsc(order.getId());
        List<Payment> payments = paymentRepository.findByOrderIdOrderByCreatedAtDesc(order.getId());
        return orderMapper.toOrderDto(order, cp, reservation, items, fulfillments, history, payments, includeInternal);
    }

    private void applyOrderTimestamps(Order order, OrderStatus status, Instant now, User actor) {
        switch (status) {
            case CONFIRMED -> {
                if (order.getConfirmedAt() == null) order.setConfirmedAt(now);
            }
            case PACKED -> {
                if (order.getConfirmedAt() == null) order.setConfirmedAt(now);
                if (order.getPackedAt() == null) order.setPackedAt(now);
            }
            case DISPATCHED -> {
                if (order.getConfirmedAt() == null) order.setConfirmedAt(now);
                if (order.getPackedAt() == null) order.setPackedAt(now);
                if (order.getDispatchedAt() == null) order.setDispatchedAt(now);
            }
            case DELIVERED -> {
                if (order.getDispatchedAt() == null) order.setDispatchedAt(now);
                if (order.getDeliveredAt() == null) order.setDeliveredAt(now);
            }
            case CANCELLED, REJECTED -> {
                if (order.getCancelledAt() == null) order.setCancelledAt(now);
                if (order.getCancelledBy() == null) order.setCancelledBy(actor);
            }
            case EXPIRED -> {
                if (order.getExpiredAt() == null) order.setExpiredAt(now);
            }
            default -> {
            }
        }
    }

    private void applyFulfillmentTimestamps(OrderFulfillment f, FulfillmentStatus status, Instant now) {
        switch (status) {
            case CONFIRMED -> {
                if (f.getConfirmedAt() == null) f.setConfirmedAt(now);
            }
            case PACKED -> {
                if (f.getConfirmedAt() == null) f.setConfirmedAt(now);
                if (f.getPackedAt() == null) f.setPackedAt(now);
            }
            case DISPATCHED -> {
                if (f.getPackedAt() == null) f.setPackedAt(now);
                if (f.getDispatchedAt() == null) f.setDispatchedAt(now);
            }
            case DELIVERED -> {
                if (f.getDispatchedAt() == null) f.setDispatchedAt(now);
                if (f.getDeliveredAt() == null) f.setDeliveredAt(now);
            }
            case CANCELLED, REJECTED -> {
                if (f.getCancelledAt() == null) f.setCancelledAt(now);
            }
            default -> {
            }
        }
    }

    private FulfillmentStatus mapOrderToFulfillmentStatus(OrderStatus s) {
        return switch (s) {
            case PLACED, PENDING -> FulfillmentStatus.PLACED;
            case CONFIRMED, PROCESSING -> FulfillmentStatus.CONFIRMED;
            case PACKED -> FulfillmentStatus.PACKED;
            case READY_FOR_DISPATCH -> FulfillmentStatus.READY_FOR_DISPATCH;
            case OUT_FOR_DELIVERY, DISPATCHED -> FulfillmentStatus.DISPATCHED;
            case DELIVERED -> FulfillmentStatus.DELIVERED;
            case CANCELLED -> FulfillmentStatus.CANCELLED;
            case REJECTED -> FulfillmentStatus.REJECTED;
            case EXPIRED -> FulfillmentStatus.EXPIRED;
        };
    }

    private boolean isTerminalFulfillmentStatus(FulfillmentStatus s) {
        return s == FulfillmentStatus.DELIVERED
                || s == FulfillmentStatus.CANCELLED
                || s == FulfillmentStatus.REJECTED
                || s == FulfillmentStatus.EXPIRED;
    }

    private void cancelPendingCodPayments(Order order, String remarks) {
        if (order.getPaymentStatus() == PaymentStatus.PENDING) {
            order.setPaymentStatus(PaymentStatus.CANCELLED);
            orderRepository.save(order);
        }
        for (Payment p : paymentRepository.findByOrderIdOrderByCreatedAtDesc(order.getId())) {
            if (p.getPaymentStatus() == PaymentStatus.PENDING) {
                p.setPaymentStatus(PaymentStatus.CANCELLED);
                p.setRemarks(remarks);
                paymentRepository.save(p);
            }
        }
    }

    private void recordStatusHistory(
            Order order,
            OrderStatus prev,
            OrderStatus next,
            User actor,
            OrderFulfillment fulfillment,
            String actorRole,
            String reason,
            String customerMessage,
            String remarks,
            boolean internal
    ) {
        OrderStatusHistory h = new OrderStatusHistory();
        h.setOrder(order);
        h.setPreviousStatus(prev);
        h.setNewStatus(next);
        h.setChangedBy(actor);
        h.setFulfillment(fulfillment);
        h.setActorRole(actorRole);
        h.setReason(reason);
        h.setCustomerVisibleMessage(customerMessage);
        h.setRemarks(remarks);
        h.setInternal(internal);
        statusHistoryRepository.save(h);
    }

    private void notifyCustomerOfOrderProgress(Order order, OrderStatus status, String visibleMsg) {
        if (status == OrderStatus.CANCELLED || status == OrderStatus.REJECTED) {
            emailNotificationService.queueOrderCancelledEmail(
                    order.getCustomer(), order.getId(), order.getOrderNumber(), visibleMsg);
        } else {
            emailNotificationService.queueOrderStatusUpdateEmail(
                    order.getCustomer(), order.getId(), order.getOrderNumber(), status.name(), visibleMsg);
        }
        notificationService.notifyUser(
                order.getCustomer(),
                "Order " + order.getOrderNumber() + " - " + status.name(),
                visibleMsg,
                NotificationType.ORDER_UPDATE,
                "ORDER",
                order.getId()
        );
    }

    private String defaultCustomerMessageForStatus(OrderStatus s) {
        return switch (s) {
            case CONFIRMED -> "Your wholesale order has been confirmed and queued for packing.";
            case PACKED -> "Your produce has been sorted, graded, and packed at Arun Wholesale Mandi.";
            case READY_FOR_DISPATCH -> "Your order is packed and staged for wholesale dispatch.";
            case DISPATCHED -> "Your wholesale order has been dispatched.";
            case DELIVERED -> "Your wholesale order has been delivered. Thank you for buying with Arun Wholesale Mandi.";
            case CANCELLED -> "Your order has been cancelled and reserved inventory has been released.";
            case REJECTED -> "Your order could not be fulfilled and reserved inventory has been released.";
            case EXPIRED -> "Your order reservation expired prior to confirmation.";
            default -> "Order status updated to " + s.name();
        };
    }

    private String trimOrNull(String val) {
        return StringUtils.hasText(val) ? val.trim() : null;
    }
}
