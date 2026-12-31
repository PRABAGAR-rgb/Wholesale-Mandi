package com.freshbulk.service;

import com.freshbulk.dto.cart.CartDto;
import com.freshbulk.dto.cart.CartItemDto;
import com.freshbulk.dto.cart.CartItemRequest;
import com.freshbulk.dto.cart.CartSyncRequest;
import com.freshbulk.entity.Address;
import com.freshbulk.entity.BulkPricing;
import com.freshbulk.entity.Cart;
import com.freshbulk.entity.CartItem;
import com.freshbulk.entity.DeliveryZone;
import com.freshbulk.entity.Product;
import com.freshbulk.entity.User;
import com.freshbulk.entity.Wishlist;
import com.freshbulk.enums.CartStatus;
import com.freshbulk.enums.DeliveryMethod;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.repository.AddressRepository;
import com.freshbulk.repository.CartItemRepository;
import com.freshbulk.repository.CartRepository;
import com.freshbulk.repository.ProductRepository;
import com.freshbulk.repository.UserRepository;
import com.freshbulk.repository.WishlistRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Customer-owned persistent wholesale cart backed by MySQL with live Phase 5 pricing and stock validation.
 */
@Service
@RequiredArgsConstructor
@PreAuthorize("hasRole('CUSTOMER')")
public class CartService {

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final WishlistRepository wishlistRepository;
    private final AddressRepository addressRepository;
    private final CartValidationService cartValidationService;
    private final DeliveryServiceabilityService deliveryServiceabilityService;

    @Transactional
    public CartDto getMyCart(Long userId) {
        Cart cart = getOrCreateActiveCart(userId);
        return buildCartDto(userId, cart);
    }

    @Transactional
    public CartDto addItem(Long userId, CartItemRequest req) {
        Cart cart = getOrCreateActiveCartLocked(userId);
        Product product = productRepository.findByIdWithDetails(req.getProductId())
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));

        Optional<CartItem> existingOpt = cartItemRepository.findByCartIdAndProductId(cart.getId(), product.getId());
        BigDecimal requestedTotal = req.getQuantity().setScale(3, RoundingMode.HALF_UP);
        if (existingOpt.isPresent()) {
            requestedTotal = existingOpt.get().getQuantity().add(requestedTotal).setScale(3, RoundingMode.HALF_UP);
        }

        BigDecimal availableStock = cartValidationService.getCurrentSellableStock(product.getId());
        cartValidationService.validateQuantityAndStock(product, requestedTotal, req.getSellingUnit(), availableStock);

        Instant now = Instant.now();
        List<BulkPricing> tiers = cartValidationService.loadActiveTiersMap(List.of(product.getId()), now)
                .getOrDefault(product.getId(), List.of());
        CartItemDto preview = cartValidationService.evaluateCartLine(
                null, product, requestedTotal, availableStock, tiers, null
        );

        CartItem item = existingOpt.orElseGet(CartItem::new);
        item.setCart(cart);
        item.setProduct(product);
        item.setQuantity(requestedTotal);
        item.setUnit(product.getBaseUnit());
        item.setEstimatedUnitPrice(preview.getApplicableUnitPrice());
        cartItemRepository.save(item);

        return buildCartDto(userId, cart);
    }

    @Transactional
    public CartDto updateItemQuantity(Long userId, Long productId, BigDecimal newQuantity) {
        Cart cart = getOrCreateActiveCartLocked(userId);
        CartItem item = cartItemRepository.findByCartIdAndProductId(cart.getId(), productId)
                .orElseThrow(() -> new ResourceNotFoundException("Item is not present in your cart"));

        Product product = productRepository.findByIdWithDetails(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
        BigDecimal availableStock = cartValidationService.getCurrentSellableStock(productId);
        cartValidationService.validateQuantityAndStock(product, newQuantity, product.getBaseUnit(), availableStock);

        BigDecimal scaled = newQuantity.setScale(3, RoundingMode.HALF_UP);
        Instant now = Instant.now();
        List<BulkPricing> tiers = cartValidationService.loadActiveTiersMap(List.of(productId), now)
                .getOrDefault(productId, List.of());
        CartItemDto preview = cartValidationService.evaluateCartLine(
                item.getId(), product, scaled, availableStock, tiers, null
        );

        item.setQuantity(scaled);
        item.setUnit(product.getBaseUnit());
        item.setEstimatedUnitPrice(preview.getApplicableUnitPrice());
        cartItemRepository.save(item);

        return buildCartDto(userId, cart);
    }

    @Transactional
    public CartDto removeItem(Long userId, Long productId) {
        Cart cart = getOrCreateActiveCartLocked(userId);
        CartItem item = cartItemRepository.findByCartIdAndProductId(cart.getId(), productId)
                .orElseThrow(() -> new ResourceNotFoundException("Cart item not found"));
        cartItemRepository.delete(item);
        return buildCartDto(userId, cart);
    }

    @Transactional
    public CartDto clearCart(Long userId) {
        Cart cart = getOrCreateActiveCartLocked(userId);
        List<CartItem> items = cartItemRepository.findByCartId(cart.getId());
        if (!items.isEmpty()) {
            cartItemRepository.deleteAllInBatch(items);
        }
        return buildCartDto(userId, cart);
    }

    @Transactional
    public CartDto moveToWishlist(Long userId, Long productId) {
        Cart cart = getOrCreateActiveCartLocked(userId);
        CartItem item = cartItemRepository.findByCartIdAndProductId(cart.getId(), productId)
                .orElseThrow(() -> new ResourceNotFoundException("Cart item not found"));

        if (!wishlistRepository.existsByUserIdAndProductId(userId, productId)) {
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("Authenticated customer not found"));
            Product product = productRepository.findByIdWithDetails(productId)
                    .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
            Wishlist w = new Wishlist();
            w.setUser(user);
            w.setProduct(product);
            wishlistRepository.save(w);
        }
        cartItemRepository.delete(item);
        return buildCartDto(userId, cart);
    }

    @Transactional
    public CartDto moveWishlistItemToCart(Long userId, Long productId, BigDecimal requestedQuantity) {
        Product product = productRepository.findByIdWithDetails(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
        BigDecimal qty = requestedQuantity != null
                ? requestedQuantity.setScale(3, RoundingMode.HALF_UP)
                : product.getMinimumOrderQuantity().setScale(3, RoundingMode.HALF_UP);

        CartItemRequest req = new CartItemRequest();
        req.setProductId(productId);
        req.setQuantity(qty);
        req.setSellingUnit(product.getBaseUnit());
        CartDto updated = addItem(userId, req);

        wishlistRepository.findByUserIdAndProductId(userId, productId)
                .ifPresent(wishlistRepository::delete);
        return updated;
    }

    /**
     * Best-effort merge of guest preview items upon login without overwriting higher DB quantities
     * and ignoring any item that fails current stock/MOQ validation.
     */
    @Transactional
    public CartDto syncGuestPreviewItems(Long userId, CartSyncRequest syncRequest) {
        Cart cart = getOrCreateActiveCartLocked(userId);
        if (syncRequest == null || syncRequest.getItems() == null || syncRequest.getItems().isEmpty()) {
            return buildCartDto(userId, cart);
        }

        for (CartItemRequest req : syncRequest.getItems()) {
            if (req == null || req.getProductId() == null || req.getQuantity() == null) {
                continue;
            }
            if (cartItemRepository.findByCartIdAndProductId(cart.getId(), req.getProductId()).isPresent()) {
                continue;
            }
            try {
                addItem(userId, req);
            } catch (BadRequestException | ResourceNotFoundException ignored) {
                // Skip invalid or out-of-stock guest preview items silently during sync
            }
        }
        return buildCartDto(userId, cart);
    }

    @Transactional
    public Cart getOrCreateActiveCart(Long userId) {
        return cartRepository.findByUserIdAndCartStatus(userId, CartStatus.ACTIVE)
                .orElseGet(() -> createNewCart(userId));
    }

    @Transactional
    public Cart getOrCreateActiveCartLocked(Long userId) {
        return cartRepository.findByUserIdAndCartStatusForUpdate(userId, CartStatus.ACTIVE)
                .orElseGet(() -> createNewCart(userId));
    }

    private Cart createNewCart(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found"));
        Cart cart = new Cart();
        cart.setUser(user);
        cart.setCartStatus(CartStatus.ACTIVE);
        return cartRepository.save(cart);
    }

    public CartDto buildCartDto(Long userId, Cart cart) {
        List<CartItem> rawItems = cartItemRepository.findByCartIdOrderByCreatedAtAsc(cart.getId());
        if (rawItems.isEmpty()) {
            return CartDto.builder()
                    .cartId(cart.getId())
                    .itemCount(0)
                    .totalQuantity(BigDecimal.ZERO.setScale(3, RoundingMode.HALF_UP))
                    .baseSubtotal(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                    .wholesaleSubtotal(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                    .totalDiscount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                    .taxAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                    .estimatedDeliveryCharge(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                    .estimatedTotal(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                    .currency("INR")
                    .checkoutEligible(false)
                    .blockingMessages(List.of("Your cart is empty."))
                    .items(List.of())
                    .updatedAt(cart.getUpdatedAt())
                    .build();
        }

        List<Long> productIds = rawItems.stream().map(i -> i.getProduct().getId()).toList();
        Map<Long, BigDecimal> stockMap = cartValidationService.loadSellableStockMap(productIds);
        Map<Long, List<BulkPricing>> tierMap = cartValidationService.loadActiveTiersMap(productIds, Instant.now());
        Map<Long, String> imageMap = cartValidationService.loadPrimaryImagesMap(productIds);

        List<CartItemDto> evaluatedItems = new ArrayList<>();
        List<String> blockingMessages = new ArrayList<>();
        BigDecimal totalQty = BigDecimal.ZERO;
        BigDecimal baseSubtotal = BigDecimal.ZERO;
        BigDecimal wholesaleSubtotal = BigDecimal.ZERO;
        BigDecimal totalDiscount = BigDecimal.ZERO;
        BigDecimal taxAmount = BigDecimal.ZERO;
        boolean checkoutEligible = true;

        for (CartItem item : rawItems) {
            Product product = item.getProduct();
            CartItemDto dto = cartValidationService.evaluateCartLine(
                    item.getId(),
                    product,
                    item.getQuantity(),
                    stockMap.getOrDefault(product.getId(), BigDecimal.ZERO),
                    tierMap.getOrDefault(product.getId(), List.of()),
                    imageMap.get(product.getId())
            );
            evaluatedItems.add(dto);
            totalQty = totalQty.add(dto.getQuantity());
            baseSubtotal = baseSubtotal.add(dto.getLineBaseAmount());
            wholesaleSubtotal = wholesaleSubtotal.add(dto.getLineSubtotal());
            totalDiscount = totalDiscount.add(dto.getLineDiscountAmount());
            taxAmount = taxAmount.add(dto.getLineTaxAmount());
            if (!dto.isAvailable()) {
                checkoutEligible = false;
                if (dto.getAvailabilityMessage() != null) {
                    blockingMessages.add(dto.getAvailabilityMessage());
                }
            }
        }

        BigDecimal estimatedDeliveryCharge = estimateDefaultDeliveryCharge(userId, wholesaleSubtotal);
        BigDecimal estimatedTotal = wholesaleSubtotal.add(taxAmount).add(estimatedDeliveryCharge).setScale(2, RoundingMode.HALF_UP);

        return CartDto.builder()
                .cartId(cart.getId())
                .itemCount(evaluatedItems.size())
                .totalQuantity(totalQty.setScale(3, RoundingMode.HALF_UP))
                .baseSubtotal(baseSubtotal.setScale(2, RoundingMode.HALF_UP))
                .wholesaleSubtotal(wholesaleSubtotal.setScale(2, RoundingMode.HALF_UP))
                .totalDiscount(totalDiscount.setScale(2, RoundingMode.HALF_UP))
                .taxAmount(taxAmount.setScale(2, RoundingMode.HALF_UP))
                .estimatedDeliveryCharge(estimatedDeliveryCharge.setScale(2, RoundingMode.HALF_UP))
                .estimatedTotal(estimatedTotal)
                .currency("INR")
                .checkoutEligible(checkoutEligible)
                .blockingMessages(blockingMessages)
                .items(evaluatedItems)
                .updatedAt(cart.getUpdatedAt())
                .build();
    }

    private BigDecimal estimateDefaultDeliveryCharge(Long userId, BigDecimal wholesaleSubtotal) {
        List<Address> addresses = addressRepository.findByUserIdOrderByIsDefaultDescCreatedAtDesc(userId);
        if (addresses.isEmpty()) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        Optional<DeliveryZone> zone = deliveryServiceabilityService.findActiveZoneByPostalCode(addresses.get(0).getPostalCode());
        if (zone.isEmpty()) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return deliveryServiceabilityService.calculateDeliveryCharge(DeliveryMethod.STANDARD, zone.get(), wholesaleSubtotal);
    }
}
