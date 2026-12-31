package com.freshbulk.service;

import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.wishlist.WishlistItemDto;
import com.freshbulk.entity.Product;
import com.freshbulk.entity.ProductImage;
import com.freshbulk.entity.User;
import com.freshbulk.entity.Wishlist;
import com.freshbulk.enums.ProductStatus;
import com.freshbulk.enums.VerificationStatus;
import com.freshbulk.exception.DuplicateResourceException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.mapper.ProductMapper;
import com.freshbulk.repository.ProductRepository;
import com.freshbulk.repository.UserRepository;
import com.freshbulk.repository.WishlistRepository;
import com.freshbulk.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Customer-owned persistent wishlist service backed by the wishlists table.
 */
@Service
@RequiredArgsConstructor
@PreAuthorize("hasRole('CUSTOMER')")
public class WishlistService {

    private static final int MAX_PAGE_SIZE = 50;

    private final WishlistRepository wishlistRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final ProductQueryService productQueryService;
    private final ProductMapper productMapper;

    @Transactional(readOnly = true)
    public PagedResponse<WishlistItemDto> getMyWishlist(int page, int size) {
        Long userId = SecurityUtils.getCurrentUserId();
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
        Page<Wishlist> wishlistPage = wishlistRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable);

        List<Wishlist> entries = wishlistPage.getContent();
        if (entries.isEmpty()) {
            return PagedResponse.fromPage(new PageImpl<>(List.of(), pageable, 0));
        }

        List<Long> productIds = entries.stream().map(w -> w.getProduct().getId()).toList();
        Map<Long, BigDecimal> stockByProduct = productQueryService.loadStockMap(productIds);
        Map<Long, List<ProductImage>> imagesByProduct = productQueryService.loadImagesMap(productIds);

        List<WishlistItemDto> items = entries.stream()
                .map(entry -> toDto(
                        entry,
                        stockByProduct.getOrDefault(entry.getProduct().getId(), BigDecimal.ZERO),
                        imagesByProduct.getOrDefault(entry.getProduct().getId(), List.of())
                ))
                .toList();

        return PagedResponse.fromPage(new PageImpl<>(items, pageable, wishlistPage.getTotalElements()));
    }

    @Transactional
    public WishlistItemDto addToWishlist(Long productId) {
        Long userId = SecurityUtils.getCurrentUserId();
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated customer not found"));

        Product product = productRepository.findById(productId)
                .filter(this::isPubliclyAvailableProduct)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found or unavailable"));

        if (wishlistRepository.existsByUserIdAndProductId(userId, productId)) {
            throw new DuplicateResourceException("Product is already in your wishlist");
        }

        Wishlist wishlist = new Wishlist();
        wishlist.setUser(user);
        wishlist.setProduct(product);
        Wishlist saved = wishlistRepository.save(wishlist);

        Map<Long, BigDecimal> stockMap = productQueryService.loadStockMap(List.of(productId));
        Map<Long, List<ProductImage>> imagesMap = productQueryService.loadImagesMap(List.of(productId));

        return toDto(
                saved,
                stockMap.getOrDefault(productId, BigDecimal.ZERO),
                imagesMap.getOrDefault(productId, List.of())
        );
    }

    @Transactional
    public void removeFromWishlist(Long productId) {
        Long userId = SecurityUtils.getCurrentUserId();
        Wishlist entry = wishlistRepository.findByUserIdAndProductId(userId, productId)
                .orElseThrow(() -> new ResourceNotFoundException("Wishlist item not found for this product"));
        wishlistRepository.delete(entry);
    }

    @Transactional(readOnly = true)
    public long getWishlistCount() {
        Long userId = SecurityUtils.getCurrentUserId();
        return wishlistRepository.countByUserId(userId);
    }

    private boolean isPubliclyAvailableProduct(Product product) {
        return product.getProductStatus() == ProductStatus.ACTIVE
                && product.getCategory() != null
                && product.getCategory().isActive()
                && product.getSupplier() != null
                && product.getSupplier().getVerificationStatus() == VerificationStatus.APPROVED;
    }

    private WishlistItemDto toDto(Wishlist entry, BigDecimal stock, List<ProductImage> images) {
        Product product = entry.getProduct();
        BigDecimal safeStock = stock != null ? stock : BigDecimal.ZERO;
        boolean purchasable = isPubliclyAvailableProduct(product) && safeStock.compareTo(BigDecimal.ZERO) > 0;

        return WishlistItemDto.builder()
                .id(entry.getId())
                .productId(product.getId())
                .productName(product.getName())
                .slug(product.getSlug())
                .sku(product.getSku())
                .categoryName(product.getCategory().getName())
                .categorySlug(product.getCategory().getSlug())
                .supplierName(product.getSupplier().getSupplierName())
                .baseUnit(product.getBaseUnit())
                .basePrice(product.getBasePrice())
                .minimumOrderQuantity(product.getMinimumOrderQuantity())
                .qualityGrade(product.getQualityGrade())
                .organic(product.isOrganic())
                .availableStock(safeStock)
                .inStock(purchasable)
                .primaryImageUrl(productMapper.resolvePrimaryImageUrl(images))
                .addedAt(entry.getCreatedAt())
                .build();
    }
}
