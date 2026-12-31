package com.freshbulk.service;

import com.freshbulk.config.OrderProperties;
import com.freshbulk.config.PaymentProperties;
import com.freshbulk.dto.cart.CartDto;
import com.freshbulk.dto.cart.CartItemDto;
import com.freshbulk.dto.checkout.CheckoutQuoteDto;
import com.freshbulk.dto.checkout.CheckoutQuoteRequest;
import com.freshbulk.dto.checkout.OrderPlaceRequest;
import com.freshbulk.dto.delivery.DeliverySlotDto;
import com.freshbulk.dto.delivery.ServiceabilityResponse;
import com.freshbulk.dto.erp.QuotationDtos;
import com.freshbulk.dto.order.OrderDto;
import com.freshbulk.entity.Address;
import com.freshbulk.entity.Cart;
import com.freshbulk.entity.CartItem;
import com.freshbulk.entity.CheckoutQuote;
import com.freshbulk.entity.CustomerProfile;
import com.freshbulk.entity.DeliverySlot;
import com.freshbulk.entity.DeliveryZone;
import com.freshbulk.entity.InventoryReservation;
import com.freshbulk.entity.InventoryReservationItem;
import com.freshbulk.entity.Order;
import com.freshbulk.entity.OrderFulfillment;
import com.freshbulk.entity.OrderIdempotencyKey;
import com.freshbulk.entity.OrderItem;
import com.freshbulk.entity.OrderStatusHistory;
import com.freshbulk.entity.Payment;
import com.freshbulk.entity.Product;
import com.freshbulk.entity.QuotationItem;
import com.freshbulk.entity.QuotationRequest;
import com.freshbulk.entity.SupplierProfile;
import com.freshbulk.entity.User;
import com.freshbulk.enums.CartStatus;
import com.freshbulk.enums.DeliveryMethod;
import com.freshbulk.enums.FulfillmentStatus;
import com.freshbulk.enums.IdempotencyStatus;
import com.freshbulk.enums.NotificationType;
import com.freshbulk.enums.OrderStatus;
import com.freshbulk.enums.PaymentMethod;
import com.freshbulk.enums.PaymentStatus;
import com.freshbulk.enums.QuoteStatus;
import com.freshbulk.enums.ReservationStatus;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.DuplicateResourceException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.mapper.DtoMapper;
import com.freshbulk.mapper.OrderMapper;
import com.freshbulk.repository.AddressRepository;
import com.freshbulk.repository.CartItemRepository;
import com.freshbulk.repository.CartRepository;
import com.freshbulk.repository.CheckoutQuoteRepository;
import com.freshbulk.repository.CustomerProfileRepository;
import com.freshbulk.repository.DeliverySlotRepository;
import com.freshbulk.repository.DeliveryZoneRepository;
import com.freshbulk.repository.InventoryBatchRepository;
import com.freshbulk.repository.InventoryReservationRepository;
import com.freshbulk.repository.OrderFulfillmentRepository;
import com.freshbulk.repository.OrderIdempotencyKeyRepository;
import com.freshbulk.repository.OrderItemRepository;
import com.freshbulk.repository.OrderRepository;
import com.freshbulk.repository.OrderStatusHistoryRepository;
import com.freshbulk.repository.PaymentRepository;
import com.freshbulk.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Authoritative server-side wholesale checkout quote generator and idempotent COD order placement engine
 * with FEFO inventory reservation, multi-supplier fulfillment grouping, and post-commit email dispatch.
 */
@Service
@RequiredArgsConstructor
@PreAuthorize("hasRole('CUSTOMER')")
public class CheckoutService {

    private final CartService cartService;
    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final AddressRepository addressRepository;
    private final DeliverySlotRepository deliverySlotRepository;
    private final CheckoutQuoteRepository quoteRepository;
    private final OrderIdempotencyKeyRepository idempotencyKeyRepository;
    private final OrderRepository orderRepository;
    private final OrderFulfillmentRepository fulfillmentRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderStatusHistoryRepository statusHistoryRepository;
    private final PaymentRepository paymentRepository;
    private final InventoryBatchRepository inventoryBatchRepository;
    private final InventoryReservationRepository reservationRepository;
    private final UserRepository userRepository;
    private final CustomerProfileRepository customerProfileRepository;
    private final DeliveryServiceabilityService serviceabilityService;
    private final InventoryReservationService inventoryReservationService;
    private final OrderNumberService orderNumberService;
    private final EmailNotificationService emailNotificationService;
    private final NotificationService notificationService;
    private final CatalogAuditService catalogAuditService;
    private final OrderMapper orderMapper;
    private final OrderProperties orderProperties;
    private final JsonMapper jsonMapper;
    private final DeliveryZoneRepository deliveryZoneRepository;
    private final CreditManagementService creditManagementService;
    private final CartValidationService cartValidationService;
    private final TaxCalculationService taxCalculationService;
    private final PaymentProperties paymentProperties;

    @Transactional
    public CheckoutQuoteDto generateQuote(Long userId, CheckoutQuoteRequest req) {
        PaymentMethod selectedMethod = req.getPaymentMethod() != null ? req.getPaymentMethod() : PaymentMethod.CASH_ON_DELIVERY;
        validateCheckoutPaymentMethod(selectedMethod);

        Cart cart = cartService.getOrCreateActiveCart(userId);
        CartDto cartDto = cartService.buildCartDto(userId, cart);
        if (cartDto.getItems().isEmpty()) {
            throw new BadRequestException("Your shopping cart is empty. Add vegetables before checking out.");
        }

        QuoteEvaluation eval = evaluateCheckoutContext(
                userId,
                cartDto,
                req.getAddressId(),
                req.getDeliveryMethod(),
                req.getScheduledDeliveryDate(),
                req.getDeliverySlotId()
        );

        // Supersede older active quotes cleanly
        List<CheckoutQuote> activeQuotes = quoteRepository.findByUserIdAndStatus(userId, QuoteStatus.ACTIVE);
        for (CheckoutQuote old : activeQuotes) {
            old.setStatus(QuoteStatus.SUPERSEDED);
        }
        if (!activeQuotes.isEmpty()) {
            quoteRepository.saveAll(activeQuotes);
        }

        Instant expiresAt = Instant.now().plus(orderProperties.getQuoteValidityMinutes(), ChronoUnit.MINUTES);
        CheckoutQuote quote = new CheckoutQuote();
        quote.setQuoteToken("QT-" + UUID.randomUUID().toString().replace("-", ""));
        quote.setUser(userRepository.getReferenceById(userId));
        quote.setCart(cart);
        quote.setAddress(eval.address());
        quote.setDeliveryZone(eval.zone());
        quote.setDeliverySlot(eval.slot());
        quote.setDeliveryMethod(req.getDeliveryMethod());
        quote.setPaymentMethod(selectedMethod);
        quote.setScheduledDeliveryDate(eval.effectiveDeliveryDate());
        quote.setBaseSubtotal(cartDto.getBaseSubtotal());
        quote.setSubtotal(cartDto.getWholesaleSubtotal());
        quote.setDiscountAmount(cartDto.getTotalDiscount());
        quote.setTaxAmount(cartDto.getTaxAmount());
        quote.setDeliveryCharge(eval.deliveryCharge());
        quote.setTotalAmount(eval.grandTotal());
        quote.setCurrency("INR");
        quote.setQuoteHash(eval.quoteHash());
        quote.setLineItemsJson(jsonMapper.writeValueAsString(cartDto.getItems()));
        quote.setStatus(QuoteStatus.ACTIVE);
        quote.setExpiresAt(expiresAt);
        quote = quoteRepository.save(quote);

        return CheckoutQuoteDto.builder()
                .id(quote.getId())
                .quoteToken(quote.getQuoteToken())
                .status(quote.getStatus())
                .deliveryMethod(quote.getDeliveryMethod())
                .paymentMethod(quote.getPaymentMethod())
                .scheduledDeliveryDate(quote.getScheduledDeliveryDate())
                .deliverySlotId(eval.slot() != null ? eval.slot().getId() : null)
                .scheduledSlotLabel(eval.slot() != null ? eval.slot().getLabel() : null)
                .deliveryAddress(eval.address() != null ? DtoMapper.toAddressDto(eval.address()) : null)
                .serviceability(eval.serviceability())
                .baseSubtotal(quote.getBaseSubtotal())
                .subtotal(quote.getSubtotal())
                .discountAmount(quote.getDiscountAmount())
                .taxAmount(quote.getTaxAmount())
                .deliveryCharge(quote.getDeliveryCharge())
                .totalAmount(quote.getTotalAmount())
                .currency(quote.getCurrency())
                .expiresAt(quote.getExpiresAt())
                .eligibleToPlaceOrder(eval.blockingReasons().isEmpty())
                .blockingReasons(eval.blockingReasons())
                .items(cartDto.getItems())
                .build();
    }

    @Transactional(readOnly = true)
    public CheckoutQuoteDto getQuoteByToken(Long userId, String quoteToken) {
        CheckoutQuote quote = quoteRepository.findByQuoteTokenAndUserId(quoteToken, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Checkout quote not found"));
        Cart cart = cartService.getOrCreateActiveCart(userId);
        CartDto cartDto = cartService.buildCartDto(userId, cart);

        QuoteEvaluation eval = evaluateCheckoutContext(
                userId,
                cartDto,
                quote.getAddress() != null ? quote.getAddress().getId() : null,
                quote.getDeliveryMethod(),
                quote.getScheduledDeliveryDate(),
                quote.getDeliverySlot() != null ? quote.getDeliverySlot().getId() : null
        );
        boolean stillValid = quote.getStatus() == QuoteStatus.ACTIVE
                && quote.getExpiresAt().isAfter(Instant.now())
                && eval.quoteHash().equals(quote.getQuoteHash());
        List<String> blockers = new ArrayList<>(eval.blockingReasons());
        if (!stillValid && quote.getStatus() == QuoteStatus.ACTIVE) {
            blockers.add("Checkout quote expired or cart prices/stock changed. Please refresh your quotation.");
        }

        return CheckoutQuoteDto.builder()
                .id(quote.getId())
                .quoteToken(quote.getQuoteToken())
                .status(quote.getExpiresAt().isBefore(Instant.now()) && quote.getStatus() == QuoteStatus.ACTIVE
                        ? QuoteStatus.EXPIRED : quote.getStatus())
                .deliveryMethod(quote.getDeliveryMethod())
                .paymentMethod(quote.getPaymentMethod())
                .scheduledDeliveryDate(quote.getScheduledDeliveryDate())
                .deliverySlotId(quote.getDeliverySlot() != null ? quote.getDeliverySlot().getId() : null)
                .scheduledSlotLabel(quote.getDeliverySlot() != null ? quote.getDeliverySlot().getLabel() : null)
                .deliveryAddress(quote.getAddress() != null ? DtoMapper.toAddressDto(quote.getAddress()) : null)
                .serviceability(eval.serviceability())
                .baseSubtotal(quote.getBaseSubtotal())
                .subtotal(quote.getSubtotal())
                .discountAmount(quote.getDiscountAmount())
                .taxAmount(quote.getTaxAmount())
                .deliveryCharge(quote.getDeliveryCharge())
                .totalAmount(quote.getTotalAmount())
                .currency(quote.getCurrency())
                .expiresAt(quote.getExpiresAt())
                .eligibleToPlaceOrder(stillValid && blockers.isEmpty())
                .blockingReasons(blockers)
                .items(cartDto.getItems())
                .build();
    }

    @Transactional
    public OrderDto placeOrder(Long userId, OrderPlaceRequest req, HttpServletRequest httpRequest) {
        validateCheckoutPaymentMethod(req.getPaymentMethod());

        String normalizedKey = req.getIdempotencyKey().trim();
        String requestHash = computeRequestHash(req);

        Optional<OrderIdempotencyKey> existingIdemOpt =
                idempotencyKeyRepository.findByUserIdAndIdempotencyKey(userId, normalizedKey);
        if (existingIdemOpt.isPresent()) {
            OrderIdempotencyKey existing = existingIdemOpt.get();
            if (!requestHash.equals(existing.getRequestHash())) {
                throw new DuplicateResourceException("Idempotency key was already used with a different checkout payload.");
            }
            if (existing.getStatus() == IdempotencyStatus.COMPLETED && existing.getOrder() != null) {
                return loadOrderDto(existing.getOrder().getId());
            }
            if (existing.getStatus() == IdempotencyStatus.PROCESSING) {
                throw new DuplicateResourceException("Order placement is already in progress for this idempotency key.");
            }
        }

        User customer = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated customer not found"));
        CustomerProfile customerProfile = customerProfileRepository.findByUserId(userId).orElse(null);

        OrderIdempotencyKey idemRecord = existingIdemOpt.orElseGet(OrderIdempotencyKey::new);
        idemRecord.setUser(customer);
        idemRecord.setIdempotencyKey(normalizedKey);
        idemRecord.setRequestHash(requestHash);
        idemRecord.setStatus(IdempotencyStatus.PROCESSING);
        idemRecord.setExpiresAt(Instant.now().plus(orderProperties.getIdempotencyKeyHours(), ChronoUnit.HOURS));
        try {
            idemRecord = idempotencyKeyRepository.saveAndFlush(idemRecord);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException("Duplicate order submission detected. Please wait and check My Orders.");
        }

        CheckoutQuote quote = quoteRepository.findByQuoteTokenAndUserId(req.getQuoteToken().trim(), userId)
                .orElseThrow(() -> new BadRequestException("Invalid or unknown checkout quote token."));
        if (quote.getStatus() != QuoteStatus.ACTIVE || quote.getExpiresAt().isBefore(Instant.now())) {
            throw new BadRequestException("Your checkout quote has expired or was already used. Please refresh your quote.");
        }
        verifyRequestMatchesQuote(req, quote);

        Cart cart = cartRepository.findByUserIdAndCartStatusForUpdate(userId, CartStatus.ACTIVE)
                .orElseThrow(() -> new BadRequestException("Your active shopping cart could not be found."));
        List<CartItem> rawCartItems = cartItemRepository.findByCartIdOrderByCreatedAtAsc(cart.getId());
        if (rawCartItems.isEmpty()) {
            throw new BadRequestException("Your shopping cart is empty.");
        }

        CartDto liveCart = cartService.buildCartDto(userId, cart);
        QuoteEvaluation liveEval = evaluateCheckoutContext(
                userId,
                liveCart,
                req.getAddressId(),
                req.getDeliveryMethod(),
                req.getScheduledDeliveryDate(),
                req.getDeliverySlotId()
        );

        if (!liveEval.blockingReasons().isEmpty()) {
            throw new BadRequestException(String.join(" ", liveEval.blockingReasons()));
        }
        if (!liveEval.quoteHash().equals(quote.getQuoteHash())) {
            quote.setStatus(QuoteStatus.SUPERSEDED);
            quoteRepository.save(quote);
            throw new BadRequestException("Prices, stock, or delivery eligibility changed since your quote was created. Please generate a new quote.");
        }

        String deliverySnapshot = buildDeliveryAddressSnapshot(customer, customerProfile, req.getDeliveryMethod(), liveEval.address());
        String billingSnapshot = buildBillingAddressSnapshot(customer, customerProfile, req.getBillingAddressId(), liveEval.address(), deliverySnapshot);

        String orderNumber = orderNumberService.generateNextOrderNumber();
        Instant now = Instant.now();

        Order order = new Order();
        order.setOrderNumber(orderNumber);
        order.setCustomer(customer);
        order.setOrderStatus(OrderStatus.PLACED);
        order.setPaymentStatus(PaymentStatus.PENDING);
        order.setPaymentMethod(req.getPaymentMethod());
        order.setDeliveryMethod(req.getDeliveryMethod());
        order.setDeliveryZone(liveEval.zone());
        order.setDeliverySlot(liveEval.slot());
        order.setScheduledSlotLabel(liveEval.slot() != null ? liveEval.slot().getLabel() : null);
        order.setScheduledDeliveryDate(liveEval.effectiveDeliveryDate());
        order.setBaseSubtotal(liveCart.getBaseSubtotal());
        order.setSubtotal(liveCart.getWholesaleSubtotal());
        order.setDiscountAmount(liveCart.getTotalDiscount());
        order.setTaxAmount(liveCart.getTaxAmount());
        order.setDeliveryCharge(liveEval.deliveryCharge());
        order.setTotalAmount(liveEval.grandTotal());
        order.setCurrency("INR");
        order.setDeliveryAddressSnapshot(deliverySnapshot);
        order.setBillingAddressSnapshot(billingSnapshot);
        order.setCustomerNotes(trimOrNull(req.getCustomerNotes()));
        order.setDeliveryInstructions(trimOrNull(req.getDeliveryInstructions()));
        order.setQuote(quote);
        order.setPlacedAt(now);
        order = orderRepository.save(order);

        // Group items by supplier for multi-supplier fulfillment tracking
        Map<Long, CartItem> cartItemByProductId = new HashMap<>();
        for (CartItem ci : rawCartItems) {
            cartItemByProductId.put(ci.getProduct().getId(), ci);
        }

        Map<Long, List<CartItemDto>> itemsBySupplier = new LinkedHashMap<>();
        for (CartItemDto dto : liveCart.getItems()) {
            itemsBySupplier.computeIfAbsent(dto.getSupplierId(), k -> new ArrayList<>()).add(dto);
        }

        List<OrderFulfillment> createdFulfillments = new ArrayList<>();
        List<OrderItem> createdItems = new ArrayList<>();
        int supplierSeq = 1;
        for (Map.Entry<Long, List<CartItemDto>> entry : itemsBySupplier.entrySet()) {
            List<CartItemDto> supplierLines = entry.getValue();
            Product firstProduct = cartItemByProductId.get(supplierLines.get(0).getProductId()).getProduct();
            SupplierProfile supplier = firstProduct.getSupplier();

            BigDecimal supSubtotal = BigDecimal.ZERO;
            BigDecimal supDiscount = BigDecimal.ZERO;
            BigDecimal supTax = BigDecimal.ZERO;
            for (CartItemDto line : supplierLines) {
                supSubtotal = supSubtotal.add(line.getLineSubtotal());
                supDiscount = supDiscount.add(line.getLineDiscountAmount());
                supTax = supTax.add(line.getLineTaxAmount());
            }

            OrderFulfillment fulfillment = new OrderFulfillment();
            fulfillment.setOrder(order);
            fulfillment.setSupplier(supplier);
            fulfillment.setFulfillmentNumber(orderNumber + "-S" + String.format("%02d", supplierSeq++));
            fulfillment.setFulfillmentStatus(FulfillmentStatus.PLACED);
            fulfillment.setSubtotal(supSubtotal.setScale(2, RoundingMode.HALF_UP));
            fulfillment.setDiscountAmount(supDiscount.setScale(2, RoundingMode.HALF_UP));
            fulfillment.setTaxAmount(supTax.setScale(2, RoundingMode.HALF_UP));
            fulfillment = fulfillmentRepository.save(fulfillment);
            createdFulfillments.add(fulfillment);

            for (CartItemDto line : supplierLines) {
                Product product = cartItemByProductId.get(line.getProductId()).getProduct();
                OrderItem oi = new OrderItem();
                oi.setOrder(order);
                oi.setFulfillment(fulfillment);
                oi.setProduct(product);
                oi.setSupplier(supplier);
                oi.setProductNameSnapshot(product.getName());
                oi.setSkuSnapshot(product.getSku());
                oi.setProductImageUrl(line.getPrimaryImageUrl());
                oi.setQualityGradeSnapshot(product.getQualityGrade());
                oi.setQuantity(line.getQuantity());
                oi.setUnit(product.getBaseUnit());
                oi.setBaseUnitPrice(line.getBaseUnitPrice());
                oi.setUnitPrice(line.getApplicableUnitPrice());
                oi.setDiscountAmount(line.getLineDiscountAmount());
                oi.setTaxRate(line.getTaxRate());
                oi.setTaxAmount(line.getLineTaxAmount());
                oi.setTotalPrice(line.getLineTotalWithTax());
                oi.setFulfillmentStatus(FulfillmentStatus.PLACED);
                createdItems.add(orderItemRepository.save(oi));
            }
        }

        // Reserve inventory atomically using FEFO row-locked batch allocation
        Instant reservationExpiresAt = now.plus(orderProperties.getPlacedReservationExpiryHours(), ChronoUnit.HOURS);
        InventoryReservation reservation = new InventoryReservation();
        reservation.setOrder(order);
        reservation.setOrderNumber(orderNumber);
        reservation.setReservationStatus(ReservationStatus.RESERVED);
        reservation.setExpiresAt(reservationExpiresAt);

        for (OrderItem oi : createdItems) {
            List<InventoryReservationService.AllocatedBatch> allocatedBatches =
                    inventoryReservationService.reserveStockFefo(
                            oi.getProduct().getId(),
                            oi.getQuantity(),
                            "ORDER",
                            order.getId(),
                            userId
                    );
            for (InventoryReservationService.AllocatedBatch alloc : allocatedBatches) {
                InventoryReservationItem iri = new InventoryReservationItem();
                iri.setReservation(reservation);
                iri.setOrderItem(oi);
                iri.setProduct(oi.getProduct());
                iri.setInventoryBatch(inventoryBatchRepository.getReferenceById(alloc.batchId()));
                iri.setReservedQuantity(alloc.allocatedQuantity());
                iri.setItemStatus("RESERVED");
                reservation.getItems().add(iri);
            }
        }
        reservationRepository.save(reservation);

        // Apply Phase 8 configurable Indian GST breakdown & total package weight snapshot
        String placeOfSupplyState = liveEval.address() != null ? liveEval.address().getState() : null;
        BigDecimal quoteTaxAmount = order.getTaxAmount();
        taxCalculationService.applyOrderTaxBreakdown(order, createdItems, order.getDeliveryCharge(), placeOfSupplyState);
        BigDecimal totalWeightKg = createdItems.stream()
                .map(i -> estimateWeightKg(i.getUnit().name(), i.getQuantity()))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(3, RoundingMode.HALF_UP);
        order.setTotalWeightKg(totalWeightKg);
        if (!taxCalculationService.getOrInitializeConfig().isGstRegistered() && quoteTaxAmount != null) {
            order.setTaxAmount(quoteTaxAmount);
            order.setTotalAmount(liveEval.grandTotal());
        } else {
            order.setTotalAmount(order.getSubtotal()
                    .add(order.getTaxAmount())
                    .add(order.getDeliveryCharge())
                    .setScale(2, RoundingMode.HALF_UP));
        }
        order = orderRepository.save(order);

        // Record payment obligation (COD, Business Credit, or Razorpay Online)
        if (req.getPaymentMethod() == PaymentMethod.CREDIT) {
            creditManagementService.reserveCreditForOrder(order);
        }
        Payment payment = new Payment();
        payment.setOrder(order);
        payment.setCustomer(customer);
        payment.setPaymentReference("PAY-" + orderNumber);
        if (req.getPaymentMethod() == PaymentMethod.RAZORPAY_ONLINE) {
            payment.setPaymentProvider("RAZORPAY");
            payment.setTransactionReference("RZP-INIT-" + orderNumber);
            payment.setExpectedAmount(order.getTotalAmount());
            payment.setExpiresAt(now.plus(paymentProperties.getExpiryMinutes(), ChronoUnit.MINUTES));
            payment.setRemarks("Online Razorpay wholesale checkout initiated.");
        } else {
            payment.setPaymentProvider("MANUAL");
            payment.setTransactionReference((req.getPaymentMethod() == PaymentMethod.CREDIT ? "CRD-" : "COD-") + orderNumber);
            payment.setExpectedAmount(order.getTotalAmount());
            payment.setRemarks(req.getPaymentMethod() == PaymentMethod.CREDIT
                    ? "Wholesale Business Credit order committed against customer credit limit."
                    : "Cash on Delivery scheduled upon wholesale delivery.");
        }
        payment.setPaymentMethod(req.getPaymentMethod());
        payment.setPaymentStatus(PaymentStatus.PENDING);
        payment.setAmount(order.getTotalAmount());
        payment.setCurrency("INR");
        paymentRepository.save(payment);

        // Initial append-only order status history
        OrderStatusHistory history = new OrderStatusHistory();
        history.setOrder(order);
        history.setPreviousStatus(null);
        history.setNewStatus(OrderStatus.PLACED);
        history.setChangedBy(customer);
        history.setActorRole("CUSTOMER");
        history.setReason("ORDER_PLACED");
        history.setCustomerVisibleMessage("Order placed successfully and inventory reserved for your wholesale shipment.");
        history.setRemarks("Order placed via " + req.getDeliveryMethod() + " / " + req.getPaymentMethod().name() + ".");
        history.setInternal(false);
        statusHistoryRepository.save(history);

        // Close quote, convert active cart, and finalize idempotency key
        quote.setStatus(QuoteStatus.CONSUMED);
        quoteRepository.save(quote);

        cart.setCartStatus(CartStatus.CONVERTED);
        cartRepository.save(cart);

        idemRecord.setOrder(order);
        idemRecord.setStatus(IdempotencyStatus.COMPLETED);
        idempotencyKeyRepository.save(idemRecord);

        // Audit & Post-commit notifications
        catalogAuditService.record(
                userId,
                "ORDER_PLACED",
                "ORDER",
                order.getId(),
                null,
                Map.of(
                        "orderNumber", orderNumber,
                        "totalAmount", order.getTotalAmount(),
                        "deliveryMethod", order.getDeliveryMethod().name(),
                        "paymentMethod", order.getPaymentMethod().name()
                ),
                "Customer placed wholesale COD order",
                httpRequest
        );

        String scheduledText = order.getScheduledDeliveryDate() != null
                ? order.getScheduledDeliveryDate().toString()
                + (order.getScheduledSlotLabel() != null ? " (" + order.getScheduledSlotLabel() + ")" : "")
                : null;
        emailNotificationService.queueOrderConfirmationEmail(
                customer,
                order.getId(),
                orderNumber,
                createdItems.size(),
                order.getDeliveryMethod().name(),
                scheduledText,
                order.getPaymentMethod().name(),
                "Rs. " + order.getTotalAmount()
        );
        notificationService.notifyUser(
                customer,
                "Order Placed: " + orderNumber,
                "Your wholesale order (" + createdItems.size() + " items, Rs. " + order.getTotalAmount()
                        + ") has been placed and stock is reserved.",
                NotificationType.ORDER_UPDATE,
                "ORDER",
                order.getId()
        );
        notificationService.notifyAdmins(
                "New Wholesale Order " + orderNumber,
                customer.getFullName() + " placed order " + orderNumber + " for Rs. " + order.getTotalAmount() + " (COD).",
                NotificationType.ORDER_UPDATE,
                "ORDER",
                order.getId()
        );
        for (OrderFulfillment fulfillment : createdFulfillments) {
            User supplierUser = fulfillment.getSupplier().getUser();
            int fItems = (int) createdItems.stream()
                    .filter(i -> i.getFulfillment().getId().equals(fulfillment.getId()))
                    .count();
            notificationService.notifyUser(
                    supplierUser,
                    "New Wholesale Order " + orderNumber,
                    "Fulfillment " + fulfillment.getFulfillmentNumber() + " (" + fItems + " items, Rs. "
                            + fulfillment.getSubtotal() + ") is awaiting confirmation.",
                    NotificationType.ORDER_UPDATE,
                    "ORDER_FULFILLMENT",
                    fulfillment.getId()
            );
            emailNotificationService.queueSupplierOrderAssignedEmail(
                    supplierUser,
                    fulfillment.getId(),
                    fulfillment.getFulfillmentNumber(),
                    orderNumber,
                    customer.getFullName(),
                    fItems,
                    "Rs. " + fulfillment.getSubtotal()
            );
        }

        return loadOrderDto(order.getId());
    }

    /**
     * Converts an accepted bulk quotation into a live wholesale order using negotiated snapshot prices
     * while preserving Phase 6 delivery serviceability, FEFO inventory reservation, credit limits, and notifications.
     */
    @Transactional
    public OrderDto placeOrderFromQuotation(
            Long userId,
            QuotationRequest quotation,
            List<QuotationItem> qtItems,
            QuotationDtos.ConvertQuotationToOrderRequest req,
            HttpServletRequest httpRequest
    ) {
        PaymentMethod method = req.getPaymentMethod() != null ? req.getPaymentMethod() : PaymentMethod.CASH_ON_DELIVERY;
        if (method != PaymentMethod.CASH_ON_DELIVERY && method != PaymentMethod.CREDIT) {
            throw new BadRequestException("Only Cash on Delivery (COD) and Approved Business Credit are supported.");
        }

        User customer = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated customer not found"));
        CustomerProfile customerProfile = customerProfileRepository.findByUserId(userId).orElse(null);

        BigDecimal baseSub = BigDecimal.ZERO;
        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal totalTax = BigDecimal.ZERO;

        for (QuotationItem qi : qtItems) {
            Product product = qi.getProduct();
            if (!cartValidationService.isProductOrderable(product)) {
                throw new BadRequestException("Product " + product.getName() + " is currently unavailable for ordering.");
            }
            BigDecimal qty = qi.getOfferedQuantity() != null ? qi.getOfferedQuantity() : qi.getRequestedQuantity();
            BigDecimal unitPrice = qi.getOfferedUnitPrice();
            if (unitPrice == null || unitPrice.compareTo(BigDecimal.ZERO) <= 0) {
                throw new BadRequestException("Negotiated unit price missing for " + qi.getProductNameSnapshot());
            }
            BigDecimal sellable = cartValidationService.getCurrentSellableStock(product.getId());
            if (sellable.compareTo(qty) < 0) {
                throw new BadRequestException("Insufficient sellable stock for " + product.getName()
                        + " (Available: " + sellable + ", Quotation qty: " + qty + ").");
            }
            baseSub = baseSub.add(qty.multiply(product.getBasePrice()).setScale(2, RoundingMode.HALF_UP));
            subtotal = subtotal.add(qty.multiply(unitPrice).setScale(2, RoundingMode.HALF_UP));
        }

        DeliveryMethod deliveryMethod = req.getDeliveryMethod() != null ? req.getDeliveryMethod() : DeliveryMethod.STANDARD;
        Address address = addressRepository.findByIdAndUserId(req.getDeliveryAddressId(), userId)
                .orElseThrow(() -> new BadRequestException("Selected delivery address not found in your account."));
        DeliveryZone zone = null;
        DeliverySlot slot = null;
        BigDecimal deliveryCharge = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        LocalDate effectiveDate = req.getScheduledDeliveryDate() != null
                ? req.getScheduledDeliveryDate()
                : (quotation.getPreferredDeliveryDate() != null
                    ? quotation.getPreferredDeliveryDate()
                    : LocalDate.now(ZoneId.of(orderProperties.getBusinessTimezone())).plusDays(1));

        if (deliveryMethod != DeliveryMethod.SELF_PICKUP) {
            ServiceabilityResponse svc = serviceabilityService.checkServiceability(address.getPostalCode(), subtotal, effectiveDate);
            if (!svc.isServiceable()) {
                throw new BadRequestException(svc.getMessage());
            }
            deliveryCharge = svc.getCalculatedDeliveryCharge().setScale(2, RoundingMode.HALF_UP);
            if (svc.getZoneId() != null) {
                zone = deliveryZoneRepository.findById(svc.getZoneId()).orElse(null);
            }
            if (req.getDeliverySlotId() != null) {
                slot = deliverySlotRepository.findById(req.getDeliverySlotId())
                        .orElseThrow(() -> new BadRequestException("Delivery slot not found"));
            }
        }

        BigDecimal qtDiscount = quotation.getDiscountAmount() != null ? quotation.getDiscountAmount() : BigDecimal.ZERO;
        BigDecimal grandTotal = subtotal.subtract(qtDiscount).max(BigDecimal.ZERO).add(totalTax).add(deliveryCharge)
                .setScale(2, RoundingMode.HALF_UP);

        String deliverySnapshot = buildDeliveryAddressSnapshot(customer, customerProfile, deliveryMethod, address);
        String billingSnapshot = buildBillingAddressSnapshot(customer, customerProfile, req.getBillingAddressId(), address, deliverySnapshot);

        String orderNumber = orderNumberService.generateNextOrderNumber();
        Instant now = Instant.now();

        Order order = new Order();
        order.setOrderNumber(orderNumber);
        order.setCustomer(customer);
        order.setOrderStatus(OrderStatus.PLACED);
        order.setPaymentStatus(PaymentStatus.PENDING);
        order.setPaymentMethod(method);
        order.setDeliveryMethod(deliveryMethod);
        order.setDeliveryZone(zone);
        order.setDeliverySlot(slot);
        order.setScheduledSlotLabel(slot != null ? slot.getLabel() : null);
        order.setScheduledDeliveryDate(effectiveDate);
        order.setBaseSubtotal(baseSub.setScale(2, RoundingMode.HALF_UP));
        order.setSubtotal(subtotal.setScale(2, RoundingMode.HALF_UP));
        order.setDiscountAmount(qtDiscount.setScale(2, RoundingMode.HALF_UP));
        order.setTaxAmount(totalTax.setScale(2, RoundingMode.HALF_UP));
        order.setDeliveryCharge(deliveryCharge);
        order.setTotalAmount(grandTotal);
        order.setCurrency("INR");
        order.setDeliveryAddressSnapshot(deliverySnapshot);
        order.setBillingAddressSnapshot(billingSnapshot);
        order.setCustomerNotes("Converted from Quotation " + quotation.getQuoteNumber());
        order.setDeliveryInstructions(trimOrNull(req.getDeliveryInstructions()));
        order.setSourceQuotationId(quotation.getId());
        order.setPlacedAt(now);
        order = orderRepository.save(order);

        Map<Long, List<QuotationItem>> bySupplier = new LinkedHashMap<>();
        for (QuotationItem qi : qtItems) {
            bySupplier.computeIfAbsent(qi.getProduct().getSupplier().getId(), k -> new ArrayList<>()).add(qi);
        }

        List<OrderFulfillment> createdFulfillments = new ArrayList<>();
        List<OrderItem> createdItems = new ArrayList<>();
        int supplierSeq = 1;
        for (List<QuotationItem> sItems : bySupplier.values()) {
            SupplierProfile supplier = sItems.get(0).getProduct().getSupplier();
            BigDecimal sSub = sItems.stream()
                    .map(i -> {
                        BigDecimal q = i.getOfferedQuantity() != null ? i.getOfferedQuantity() : i.getRequestedQuantity();
                        return q.multiply(i.getOfferedUnitPrice()).setScale(2, RoundingMode.HALF_UP);
                    })
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            OrderFulfillment fulfillment = new OrderFulfillment();
            fulfillment.setOrder(order);
            fulfillment.setSupplier(supplier);
            fulfillment.setFulfillmentNumber(orderNumber + "-S" + String.format("%02d", supplierSeq++));
            fulfillment.setFulfillmentStatus(FulfillmentStatus.PLACED);
            fulfillment.setSubtotal(sSub.setScale(2, RoundingMode.HALF_UP));
            fulfillment.setDiscountAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
            fulfillment.setTaxAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
            fulfillment = fulfillmentRepository.save(fulfillment);
            createdFulfillments.add(fulfillment);

            for (QuotationItem qi : sItems) {
                Product p = qi.getProduct();
                BigDecimal q = qi.getOfferedQuantity() != null ? qi.getOfferedQuantity() : qi.getRequestedQuantity();
                BigDecimal lineTotal = q.multiply(qi.getOfferedUnitPrice()).setScale(2, RoundingMode.HALF_UP);
                OrderItem oi = new OrderItem();
                oi.setOrder(order);
                oi.setFulfillment(fulfillment);
                oi.setProduct(p);
                oi.setSupplier(supplier);
                oi.setProductNameSnapshot(p.getName());
                oi.setSkuSnapshot(p.getSku());
                oi.setQualityGradeSnapshot(p.getQualityGrade());
                oi.setQuantity(q.setScale(3, RoundingMode.HALF_UP));
                oi.setUnit(qi.getUnit());
                oi.setBaseUnitPrice(p.getBasePrice());
                oi.setUnitPrice(qi.getOfferedUnitPrice());
                oi.setDiscountAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
                oi.setTaxRate(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
                oi.setTaxAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
                oi.setTotalPrice(lineTotal);
                oi.setFulfillmentStatus(FulfillmentStatus.PLACED);
                createdItems.add(orderItemRepository.save(oi));
            }
        }

        InventoryReservation reservation = new InventoryReservation();
        reservation.setOrder(order);
        reservation.setOrderNumber(orderNumber);
        reservation.setReservationStatus(ReservationStatus.RESERVED);
        reservation.setExpiresAt(now.plus(orderProperties.getPlacedReservationExpiryHours(), ChronoUnit.HOURS));

        for (OrderItem oi : createdItems) {
            List<InventoryReservationService.AllocatedBatch> allocatedBatches =
                    inventoryReservationService.reserveStockFefo(
                            oi.getProduct().getId(),
                            oi.getQuantity(),
                            "ORDER",
                            order.getId(),
                            userId
                    );
            for (InventoryReservationService.AllocatedBatch alloc : allocatedBatches) {
                InventoryReservationItem iri = new InventoryReservationItem();
                iri.setReservation(reservation);
                iri.setOrderItem(oi);
                iri.setProduct(oi.getProduct());
                iri.setInventoryBatch(inventoryBatchRepository.getReferenceById(alloc.batchId()));
                iri.setReservedQuantity(alloc.allocatedQuantity());
                iri.setItemStatus("RESERVED");
                reservation.getItems().add(iri);
            }
        }
        reservationRepository.save(reservation);

        if (method == PaymentMethod.CREDIT) {
            creditManagementService.reserveCreditForOrder(order);
        }
        Payment payment = new Payment();
        payment.setOrder(order);
        payment.setTransactionReference((method == PaymentMethod.CREDIT ? "CRD-" : "COD-") + orderNumber);
        payment.setPaymentMethod(method);
        payment.setPaymentStatus(PaymentStatus.PENDING);
        payment.setAmount(order.getTotalAmount());
        payment.setCurrency("INR");
        payment.setRemarks("Converted from Quotation " + quotation.getQuoteNumber() + " (" + method.name() + ").");
        paymentRepository.save(payment);

        OrderStatusHistory history = new OrderStatusHistory();
        history.setOrder(order);
        history.setNewStatus(OrderStatus.PLACED);
        history.setChangedBy(customer);
        history.setActorRole("CUSTOMER");
        history.setReason("QUOTATION_CONVERTED");
        history.setCustomerVisibleMessage("Order placed from accepted quotation " + quotation.getQuoteNumber() + " and inventory reserved.");
        history.setInternal(false);
        statusHistoryRepository.save(history);

        emailNotificationService.queueOrderConfirmationEmail(
                customer, order.getId(), orderNumber, createdItems.size(),
                deliveryMethod.name(), effectiveDate.toString(), method.name(), "Rs. " + order.getTotalAmount());
        notificationService.notifyUser(
                customer,
                "Order Created from Quotation: " + orderNumber,
                "Quotation " + quotation.getQuoteNumber() + " converted to order " + orderNumber + " (Rs. " + order.getTotalAmount() + ").",
                NotificationType.ORDER_UPDATE,
                "ORDER",
                order.getId()
        );
        for (OrderFulfillment f : createdFulfillments) {
            notificationService.notifyUser(
                    f.getSupplier().getUser(),
                    "New Wholesale Order " + orderNumber,
                    "Fulfillment " + f.getFulfillmentNumber() + " assigned from bulk quotation.",
                    NotificationType.ORDER_UPDATE,
                    "ORDER_FULFILLMENT",
                    f.getId()
            );
        }

        return loadOrderDto(order.getId());
    }

    private OrderDto loadOrderDto(Long orderId) {
        Order order = orderRepository.findByIdWithDetails(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        CustomerProfile cp = customerProfileRepository.findByUserId(order.getCustomer().getId()).orElse(null);
        InventoryReservation reservation = reservationRepository.findByOrderId(order.getId()).orElse(null);
        List<OrderItem> items = orderItemRepository.findByOrderIdOrderByIdAsc(order.getId());
        List<OrderFulfillment> fulfillments = fulfillmentRepository.findByOrderIdOrderByIdAsc(order.getId());
        List<OrderStatusHistory> history = statusHistoryRepository.findByOrderIdAndInternalFalseOrderByCreatedAtAsc(order.getId());
        List<Payment> payments = paymentRepository.findByOrderIdOrderByCreatedAtDesc(order.getId());
        return orderMapper.toOrderDto(order, cp, reservation, items, fulfillments, history, payments, false);
    }

    private QuoteEvaluation evaluateCheckoutContext(
            Long userId,
            CartDto cartDto,
            Long addressId,
            DeliveryMethod deliveryMethod,
            LocalDate requestedDate,
            Long deliverySlotId
    ) {
        List<String> blockers = new ArrayList<>();
        if (!cartDto.isCheckoutEligible()) {
            blockers.addAll(cartDto.getBlockingMessages());
        }

        Address address = null;
        DeliveryZone zone = null;
        DeliverySlot slot = null;
        ServiceabilityResponse serviceability = null;
        LocalDate effectiveDate;
        LocalDate todayIst = LocalDate.now(ZoneId.of(orderProperties.getBusinessTimezone()));

        if (deliveryMethod == DeliveryMethod.SELF_PICKUP) {
            if (addressId != null) {
                address = addressRepository.findByIdAndUserId(addressId, userId)
                        .orElseThrow(() -> new BadRequestException("Selected address was not found in your account."));
            }
            effectiveDate = requestedDate != null ? requestedDate : todayIst;
            if (effectiveDate.isBefore(todayIst)
                    || effectiveDate.isAfter(todayIst.plusDays(orderProperties.getMaxScheduledDaysAhead()))) {
                blockers.add("Pickup date must be within the next " + orderProperties.getMaxScheduledDaysAhead() + " days.");
            }
            serviceability = ServiceabilityResponse.builder()
                    .serviceable(true)
                    .postalCode(address != null ? address.getPostalCode() : "600092")
                    .message("Self Pickup enabled at " + orderProperties.getSelfPickupAddress())
                    .calculatedDeliveryCharge(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                    .earliestDeliveryDate(todayIst)
                    .selfPickupAddress(orderProperties.getSelfPickupAddress())
                    .availableSlots(List.of())
                    .build();
        } else {
            if (addressId == null) {
                blockers.add("Please select a delivery address for " + deliveryMethod.name() + " delivery.");
                effectiveDate = requestedDate != null ? requestedDate : todayIst.plusDays(1);
            } else {
                address = addressRepository.findByIdAndUserId(addressId, userId)
                        .orElseThrow(() -> new BadRequestException("Selected delivery address was not found in your account."));
                serviceability = serviceabilityService.checkServiceability(
                        address.getPostalCode(),
                        cartDto.getWholesaleSubtotal(),
                        requestedDate
                );
                if (!serviceability.isServiceable() || serviceability.getZoneId() == null) {
                    blockers.add(serviceability.getMessage());
                    effectiveDate = requestedDate != null ? requestedDate : todayIst.plusDays(1);
                } else {
                    zone = serviceabilityService.findActiveZoneByPostalCode(address.getPostalCode()).orElse(null);
                    if (zone == null) {
                        blockers.add("No active delivery zone matches PIN code " + address.getPostalCode() + ".");
                    } else if (cartDto.getWholesaleSubtotal().compareTo(zone.getMinimumOrderAmount()) < 0) {
                        blockers.add("Minimum wholesale order amount for " + zone.getZoneName()
                                + " is Rs. " + zone.getMinimumOrderAmount() + ".");
                    }
                    LocalDate earliest = serviceability.getEarliestDeliveryDate() != null
                            ? serviceability.getEarliestDeliveryDate() : todayIst.plusDays(1);

                    if (deliveryMethod == DeliveryMethod.SCHEDULED) {
                        if (requestedDate == null) {
                            blockers.add("Please choose a scheduled delivery date.");
                            effectiveDate = earliest;
                        } else if (requestedDate.isBefore(earliest)) {
                            blockers.add("Earliest serviceable date for PIN " + address.getPostalCode()
                                    + " is " + earliest + ".");
                            effectiveDate = requestedDate;
                        } else if (requestedDate.isAfter(todayIst.plusDays(orderProperties.getMaxScheduledDaysAhead()))) {
                            blockers.add("Delivery cannot be scheduled more than "
                                    + orderProperties.getMaxScheduledDaysAhead() + " days ahead.");
                            effectiveDate = requestedDate;
                        } else {
                            effectiveDate = requestedDate;
                        }

                        if (deliverySlotId == null) {
                            blockers.add("Please select a delivery time slot.");
                        } else {
                            slot = deliverySlotRepository.findById(deliverySlotId)
                                    .filter(DeliverySlot::isActive)
                                    .orElse(null);
                            if (slot == null) {
                                blockers.add("Selected delivery slot is unavailable.");
                            } else {
                                final Long slotIdFinal = slot.getId();
                                DeliverySlotDto slotCapacity = serviceabilityService
                                        .getAvailableSlotsForDate(effectiveDate)
                                        .stream()
                                        .filter(s -> s.getId().equals(slotIdFinal))
                                        .findFirst()
                                        .orElse(null);
                                if (slotCapacity == null || !slotCapacity.isAvailable()) {
                                    blockers.add("Selected delivery slot is full for " + effectiveDate + ". Please pick another slot.");
                                }
                            }
                        }
                    } else {
                        effectiveDate = requestedDate != null && !requestedDate.isBefore(earliest) ? requestedDate : earliest;
                        if (deliverySlotId != null) {
                            slot = deliverySlotRepository.findById(deliverySlotId)
                                    .filter(DeliverySlot::isActive)
                                    .orElse(null);
                        }
                    }
                }
            }
        }

        BigDecimal deliveryCharge = serviceabilityService.calculateDeliveryCharge(
                deliveryMethod, zone, cartDto.getWholesaleSubtotal());
        BigDecimal grandTotal = cartDto.getWholesaleSubtotal()
                .add(cartDto.getTaxAmount())
                .add(deliveryCharge)
                .setScale(2, RoundingMode.HALF_UP);

        String quoteHash = computeQuoteHash(
                cartDto.getItems(),
                deliveryMethod,
                address != null ? address.getId() : null,
                zone != null ? zone.getId() : null,
                slot != null ? slot.getId() : null,
                effectiveDate,
                deliveryCharge,
                grandTotal
        );

        return new QuoteEvaluation(
                address, zone, slot, serviceability, effectiveDate, deliveryCharge, grandTotal, quoteHash, blockers
        );
    }

    private void verifyRequestMatchesQuote(OrderPlaceRequest req, CheckoutQuote quote) {
        if (req.getDeliveryMethod() != quote.getDeliveryMethod()) {
            throw new BadRequestException("Delivery method does not match your active checkout quote.");
        }
        Long quoteAddressId = quote.getAddress() != null ? quote.getAddress().getId() : null;
        if (!Objects.equals(req.getAddressId(), quoteAddressId)) {
            throw new BadRequestException("Selected delivery address does not match your active checkout quote.");
        }
        Long quoteSlotId = quote.getDeliverySlot() != null ? quote.getDeliverySlot().getId() : null;
        if (!Objects.equals(req.getDeliverySlotId(), quoteSlotId)) {
            throw new BadRequestException("Selected delivery slot does not match your active checkout quote.");
        }
        if (req.getScheduledDeliveryDate() != null
                && !Objects.equals(req.getScheduledDeliveryDate(), quote.getScheduledDeliveryDate())) {
            throw new BadRequestException("Scheduled delivery date does not match your active checkout quote.");
        }
    }

    private String computeQuoteHash(
            List<CartItemDto> items,
            DeliveryMethod deliveryMethod,
            Long addressId,
            Long zoneId,
            Long slotId,
            LocalDate deliveryDate,
            BigDecimal deliveryCharge,
            BigDecimal grandTotal
    ) {
        StringBuilder sb = new StringBuilder();
        items.stream()
                .sorted(Comparator.comparing(CartItemDto::getProductId))
                .forEach(item -> sb.append(item.getProductId()).append(':')
                        .append(item.getQuantity().toPlainString()).append(':')
                        .append(item.getApplicableUnitPrice().toPlainString()).append(':')
                        .append(item.getLineTaxAmount().toPlainString()).append(';'));
        sb.append('|').append(deliveryMethod.name())
                .append('|').append(addressId)
                .append('|').append(zoneId)
                .append('|').append(slotId)
                .append('|').append(deliveryDate)
                .append('|').append(deliveryCharge.toPlainString())
                .append('|').append(grandTotal.toPlainString());
        return sha256Hex(sb.toString());
    }

    private String computeRequestHash(OrderPlaceRequest req) {
        String canonical = String.join("|",
                req.getQuoteToken().trim(),
                String.valueOf(req.getAddressId()),
                String.valueOf(req.getBillingAddressId()),
                req.getDeliveryMethod().name(),
                req.getPaymentMethod().name(),
                String.valueOf(req.getScheduledDeliveryDate()),
                String.valueOf(req.getDeliverySlotId())
        );
        return sha256Hex(canonical);
    }

    private String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to compute hash", ex);
        }
    }

    private String buildDeliveryAddressSnapshot(
            User customer,
            CustomerProfile customerProfile,
            DeliveryMethod deliveryMethod,
            Address address
    ) {
        if (deliveryMethod == DeliveryMethod.SELF_PICKUP && address == null) {
            return jsonMapper.writeValueAsString(Map.of(
                    "type", "SELF_PICKUP",
                    "recipientName", customer.getFullName(),
                    "phoneNumber", customer.getPhoneNumber() != null ? customer.getPhoneNumber() : "",
                    "businessName", customerProfile != null ? customerProfile.getBusinessName() : "",
                    "pickupLocation", orderProperties.getSelfPickupAddress()
            ));
        }
        return formatAddressSnapshot(address, customerProfile);
    }

    private String buildBillingAddressSnapshot(
            User customer,
            CustomerProfile customerProfile,
            Long billingAddressId,
            Address deliveryAddress,
            String fallbackSnapshot
    ) {
        if (billingAddressId != null) {
            Address billing = addressRepository.findByIdAndUserId(billingAddressId, customer.getId())
                    .orElseThrow(() -> new BadRequestException("Selected billing address was not found in your account."));
            return formatAddressSnapshot(billing, customerProfile);
        }
        if (deliveryAddress != null) {
            return formatAddressSnapshot(deliveryAddress, customerProfile);
        }
        return fallbackSnapshot;
    }

    private String formatAddressSnapshot(Address address, CustomerProfile cp) {
        Map<String, Object> snap = new LinkedHashMap<>();
        snap.put("addressId", address.getId());
        snap.put("addressType", address.getAddressType().name());
        snap.put("recipientName", address.getRecipientName());
        snap.put("phoneNumber", address.getPhoneNumber());
        snap.put("businessName", cp != null ? cp.getBusinessName() : null);
        snap.put("addressLine1", address.getAddressLine1());
        snap.put("addressLine2", address.getAddressLine2());
        snap.put("landmark", address.getLandmark());
        snap.put("city", address.getCity());
        snap.put("district", address.getDistrict());
        snap.put("state", address.getState());
        snap.put("postalCode", address.getPostalCode());
        snap.put("country", address.getCountry());
        return jsonMapper.writeValueAsString(snap);
    }

    private void validateCheckoutPaymentMethod(PaymentMethod method) {
        if (method == PaymentMethod.CASH_ON_DELIVERY || method == PaymentMethod.CREDIT) {
            return;
        }
        if (method == PaymentMethod.RAZORPAY_ONLINE) {
            if (!paymentProperties.isGatewayEnabled()) {
                throw new BadRequestException("Online Razorpay payment gateway is currently disabled. Choose Cash on Delivery or Approved Business Credit.");
            }
            return;
        }
        throw new BadRequestException("Only Cash on Delivery (COD), Approved Business Credit, and enabled Razorpay Online are supported.");
    }

    private BigDecimal estimateWeightKg(String unitName, BigDecimal qty) {
        if (qty == null) return BigDecimal.ZERO;
        return switch (unitName) {
            case "KG" -> qty;
            case "GRAM" -> qty.divide(new BigDecimal("1000"), 3, RoundingMode.HALF_UP);
            case "QUINTAL" -> qty.multiply(new BigDecimal("100"));
            case "TONNE" -> qty.multiply(new BigDecimal("1000"));
            default -> qty;
        };
    }

    private String trimOrNull(String val) {
        return StringUtils.hasText(val) ? val.trim() : null;
    }

    private record QuoteEvaluation(
            Address address,
            DeliveryZone zone,
            DeliverySlot slot,
            ServiceabilityResponse serviceability,
            LocalDate effectiveDeliveryDate,
            BigDecimal deliveryCharge,
            BigDecimal grandTotal,
            String quoteHash,
            List<String> blockingReasons
    ) {
    }
}
