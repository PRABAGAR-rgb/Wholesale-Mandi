package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.cart.CartDto;
import com.freshbulk.dto.cart.CartItemRequest;
import com.freshbulk.dto.cart.CartQuantityUpdateRequest;
import com.freshbulk.dto.cart.CartSyncRequest;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.CartService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

@RestController
@RequestMapping("/api/v1/cart")
@RequiredArgsConstructor
@PreAuthorize("hasRole('CUSTOMER') and hasAuthority('PERM_MANAGE_OWN_CART')")
@Tag(name = "Shopping Cart", description = "Persistent customer wholesale shopping cart")
public class CartController {

    private final CartService cartService;

    @GetMapping
    @Operation(summary = "Retrieve authenticated customer cart with live wholesale pricing and stock")
    public ResponseEntity<ApiResponse<CartDto>> getMyCart() {
        return ResponseEntity.ok(ApiResponse.ok(
                "Shopping cart retrieved",
                cartService.getMyCart(SecurityUtils.getCurrentUserId())
        ));
    }

    @PostMapping("/items")
    @Operation(summary = "Add product or increment quantity in persistent wholesale cart")
    public ResponseEntity<ApiResponse<CartDto>> addItem(@Valid @RequestBody CartItemRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Item added to shopping cart",
                cartService.addItem(SecurityUtils.getCurrentUserId(), request)
        ));
    }

    @PutMapping("/items/{productId}")
    @Operation(summary = "Update item quantity in persistent wholesale cart")
    public ResponseEntity<ApiResponse<CartDto>> updateQuantity(
            @PathVariable Long productId,
            @Valid @RequestBody CartQuantityUpdateRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Cart item quantity updated",
                cartService.updateItemQuantity(SecurityUtils.getCurrentUserId(), productId, request.getQuantity())
        ));
    }

    @DeleteMapping("/items/{productId}")
    @Operation(summary = "Remove a product from persistent cart")
    public ResponseEntity<ApiResponse<CartDto>> removeItem(@PathVariable Long productId) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Item removed from cart",
                cartService.removeItem(SecurityUtils.getCurrentUserId(), productId)
        ));
    }

    @DeleteMapping
    @Operation(summary = "Clear all items from persistent cart")
    public ResponseEntity<ApiResponse<CartDto>> clearCart() {
        return ResponseEntity.ok(ApiResponse.ok(
                "Shopping cart cleared",
                cartService.clearCart(SecurityUtils.getCurrentUserId())
        ));
    }

    @PostMapping("/items/{productId}/move-to-wishlist")
    @Operation(summary = "Move a cart item to customer wishlist")
    public ResponseEntity<ApiResponse<CartDto>> moveToWishlist(@PathVariable Long productId) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Item moved to saved wishlist",
                cartService.moveToWishlist(SecurityUtils.getCurrentUserId(), productId)
        ));
    }

    @PostMapping("/from-wishlist/{productId}")
    @Operation(summary = "Move a wishlist item into the persistent cart using MOQ or requested quantity")
    public ResponseEntity<ApiResponse<CartDto>> moveWishlistItemToCart(
            @PathVariable Long productId,
            @RequestParam(required = false) BigDecimal quantity
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Wishlist item moved to shopping cart",
                cartService.moveWishlistItemToCart(SecurityUtils.getCurrentUserId(), productId, quantity)
        ));
    }

    @PostMapping("/sync-preview")
    @Operation(summary = "Merge non-authoritative guest preview items upon login with full backend validation")
    public ResponseEntity<ApiResponse<CartDto>> syncGuestPreview(@Valid @RequestBody CartSyncRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Cart preview synced",
                cartService.syncGuestPreviewItems(SecurityUtils.getCurrentUserId(), request)
        ));
    }
}
