package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.wishlist.AddWishlistItemRequest;
import com.freshbulk.dto.wishlist.WishlistItemDto;
import com.freshbulk.service.WishlistService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/wishlist")
@RequiredArgsConstructor
@PreAuthorize("hasRole('CUSTOMER') and hasAuthority('PERM_MANAGE_OWN_WISHLIST')")
@Tag(name = "Wishlist", description = "Authenticated customer wishlist management endpoints")
public class WishlistController {

    private final WishlistService wishlistService;

    @GetMapping
    @Operation(summary = "Get current customer's wishlist items")
    public ResponseEntity<ApiResponse<PagedResponse<WishlistItemDto>>> getWishlist(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PagedResponse<WishlistItemDto> wishlist = wishlistService.getMyWishlist(page, size);
        return ResponseEntity.ok(ApiResponse.ok("Wishlist retrieved successfully", wishlist));
    }

    @PostMapping("/items")
    @Operation(summary = "Add a wholesale vegetable to the current customer's wishlist")
    public ResponseEntity<ApiResponse<WishlistItemDto>> addWishlistItem(
            @Valid @RequestBody AddWishlistItemRequest request
    ) {
        WishlistItemDto created = wishlistService.addToWishlist(request.getProductId());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Product added to wishlist", created));
    }

    @DeleteMapping("/items/{productId}")
    @Operation(summary = "Remove a product from the current customer's wishlist")
    public ResponseEntity<ApiResponse<Void>> removeWishlistItem(@PathVariable Long productId) {
        wishlistService.removeFromWishlist(productId);
        return ResponseEntity.ok(ApiResponse.ok("Product removed from wishlist", null));
    }

    @GetMapping("/count")
    @Operation(summary = "Get total wishlist item count for the current customer")
    public ResponseEntity<ApiResponse<Map<String, Long>>> getWishlistCount() {
        long count = wishlistService.getWishlistCount();
        return ResponseEntity.ok(ApiResponse.ok("Wishlist count retrieved", Map.of("count", count)));
    }
}
