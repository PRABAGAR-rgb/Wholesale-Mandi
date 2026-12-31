package com.freshbulk.service;

import com.freshbulk.dto.market.MarketPriceItemDto;
import com.freshbulk.dto.market.PriceHistoryPointDto;
import com.freshbulk.dto.pricing.BulkDailyPriceUpdateRequest;
import com.freshbulk.dto.pricing.BulkPricingTierRequest;
import com.freshbulk.dto.pricing.PricePreviewRequest;
import com.freshbulk.dto.pricing.PricePreviewResponse;
import com.freshbulk.dto.pricing.PriceUpdateRequest;
import com.freshbulk.dto.product.BulkPricingTierDto;
import com.freshbulk.entity.BulkPricing;
import com.freshbulk.entity.PriceHistory;
import com.freshbulk.entity.Product;
import com.freshbulk.entity.User;
import com.freshbulk.enums.ProductStatus;
import com.freshbulk.enums.VerificationStatus;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.ForbiddenActionException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.mapper.ProductMapper;
import com.freshbulk.repository.BulkPricingRepository;
import com.freshbulk.repository.InventoryBatchRepository;
import com.freshbulk.repository.PriceHistoryRepository;
import com.freshbulk.repository.ProductRepository;
import com.freshbulk.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Authoritative wholesale price management, bulk tier validation, and price-preview calculator.
 */
@Service
@RequiredArgsConstructor
public class PricingManagementService {

    public static final String ARUN_PRICE_SOURCE = "Arun Wholesale Mandi price";
    private static final BigDecimal STEP_TOLERANCE_SCALE = new BigDecimal("1000");

    private final ProductRepository productRepository;
    private final PriceHistoryRepository priceHistoryRepository;
    private final BulkPricingRepository bulkPricingRepository;
    private final InventoryBatchRepository inventoryBatchRepository;
    private final UserRepository userRepository;
    private final ProductMapper productMapper;
    private final CatalogAuditService catalogAuditService;
    private final EmailNotificationService emailNotificationService;

    @Transactional
    public MarketPriceItemDto updateProductPrice(
            Long productId,
            PriceUpdateRequest req,
            Long actorUserId,
            Long requiredSupplierId,
            HttpServletRequest httpRequest
    ) {
        Product product = findAccessibleProduct(productId, requiredSupplierId);
        User actor = userRepository.findById(actorUserId).orElse(null);

        BigDecimal oldPrice = product.getBasePrice().setScale(2, RoundingMode.HALF_UP);
        BigDecimal newPrice = req.getNewPrice().setScale(2, RoundingMode.HALF_UP);
        if (newPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Selling price must be greater than zero");
        }

        Instant effectiveAt = req.getEffectiveAt() != null ? req.getEffectiveAt() : Instant.now();
        String reason = StringUtils.hasText(req.getReason()) ? req.getReason().trim() : "Daily Arun Wholesale Mandi price update";

        PriceHistory history = new PriceHistory();
        history.setProduct(product);
        history.setOldPrice(oldPrice);
        history.setNewPrice(newPrice);
        history.setPriceDifference(newPrice.subtract(oldPrice).setScale(2, RoundingMode.HALF_UP));
        history.setMarketReferencePrice(req.getMarketReferencePrice() != null
                ? req.getMarketReferencePrice().setScale(2, RoundingMode.HALF_UP) : null);
        history.setPriceSource(ARUN_PRICE_SOURCE);
        history.setEffectiveAt(effectiveAt);
        history.setScheduledFor(req.getEffectiveAt());
        history.setApplied(true);
        history.setChangedBy(actor);
        history.setReason(reason);
        priceHistoryRepository.save(history);

        product.setBasePrice(newPrice);
        product.setUpdatedBy(actor);
        productRepository.save(product);

        catalogAuditService.record(
                actorUserId,
                "PRICE_UPDATED",
                "PRODUCT",
                product.getId(),
                Map.of("basePrice", oldPrice),
                Map.of("basePrice", newPrice),
                reason,
                httpRequest
        );

        User supplierUser = product.getSupplier() != null ? product.getSupplier().getUser() : null;
        if (supplierUser != null && oldPrice.compareTo(newPrice) != 0) {
            emailNotificationService.queuePriceUpdateAlert(
                    supplierUser,
                    product.getName(),
                    product.getSku(),
                    "₹" + oldPrice + " / " + product.getBaseUnit().name(),
                    "₹" + newPrice + " / " + product.getBaseUnit().name(),
                    reason,
                    product.getSlug()
            );
        }

        return buildMarketPriceItem(product, history);
    }

    @Transactional
    public List<MarketPriceItemDto> bulkUpdateDailyPrices(
            BulkDailyPriceUpdateRequest req,
            Long actorUserId,
            Long requiredSupplierId,
            HttpServletRequest httpRequest
    ) {
        List<MarketPriceItemDto> results = new ArrayList<>();
        for (BulkDailyPriceUpdateRequest.PriceItem item : req.getItems()) {
            PriceUpdateRequest single = new PriceUpdateRequest();
            single.setNewPrice(item.getNewPrice());
            single.setMarketReferencePrice(item.getMarketReferencePrice());
            single.setEffectiveAt(req.getEffectiveAt());
            single.setReason(req.getReason());
            results.add(updateProductPrice(item.getProductId(), single, actorUserId, requiredSupplierId, httpRequest));
        }
        return results;
    }

    @Transactional(readOnly = true)
    public List<BulkPricingTierDto> getBulkPricingTiers(Long productId, Long requiredSupplierId) {
        findAccessibleProduct(productId, requiredSupplierId);
        return bulkPricingRepository.findByProductIdOrderByMinimumQuantityAsc(productId)
                .stream()
                .map(productMapper::toBulkPricingTierDto)
                .toList();
    }

    @Transactional
    public List<BulkPricingTierDto> replaceBulkPricingTiers(
            Long productId,
            List<BulkPricingTierRequest> requests,
            Long actorUserId,
            Long requiredSupplierId,
            HttpServletRequest httpRequest
    ) {
        Product product = findAccessibleProduct(productId, requiredSupplierId);
        List<BulkPricingTierRequest> safeRequests = requests == null ? List.of() : requests;

        validateNoOverlappingTiers(safeRequests);

        List<BulkPricing> previous = bulkPricingRepository.findByProductIdOrderByMinimumQuantityAsc(productId);
        bulkPricingRepository.deleteByProductId(productId);
        bulkPricingRepository.flush();

        Instant now = Instant.now();
        List<BulkPricing> saved = new ArrayList<>();
        for (BulkPricingTierRequest tierReq : safeRequests) {
            BulkPricing tier = new BulkPricing();
            tier.setProduct(product);
            tier.setMinimumQuantity(tierReq.getMinimumQuantity().setScale(3, RoundingMode.HALF_UP));
            tier.setMaximumQuantity(tierReq.getMaximumQuantity() != null
                    ? tierReq.getMaximumQuantity().setScale(3, RoundingMode.HALF_UP) : null);
            tier.setPricePerUnit(tierReq.getPricePerUnit().setScale(2, RoundingMode.HALF_UP));
            Instant from = tierReq.getEffectiveFrom() != null ? tierReq.getEffectiveFrom() : now;
            if (tierReq.getEffectiveUntil() != null && !tierReq.getEffectiveUntil().isAfter(from)) {
                throw new BadRequestException("Tier effectiveUntil must be after effectiveFrom");
            }
            tier.setEffectiveFrom(from);
            tier.setEffectiveUntil(tierReq.getEffectiveUntil());
            tier.setActive(tierReq.getActive() == null || tierReq.getActive());
            saved.add(bulkPricingRepository.save(tier));
        }

        catalogAuditService.record(
                actorUserId,
                "BULK_PRICING_UPDATED",
                "PRODUCT",
                product.getId(),
                Map.of("previousTierCount", previous.size()),
                Map.of("newTierCount", saved.size()),
                "Bulk pricing tiers replaced",
                httpRequest
        );

        return saved.stream().map(productMapper::toBulkPricingTierDto).toList();
    }

    @Transactional(readOnly = true)
    public Page<PriceHistoryPointDto> getPriceHistory(
            Long productId,
            Instant from,
            Instant to,
            Long requiredSupplierId,
            Pageable pageable
    ) {
        findAccessibleProduct(productId, requiredSupplierId);
        return priceHistoryRepository.searchHistory(requiredSupplierId, productId, from, to, pageable)
                .map(this::toHistoryDto);
    }

    /**
     * Authoritative backend wholesale pricing calculator (all-units tier pricing, HALF_UP scale 2).
     * Never creates an order or reserves inventory.
     */
    @Transactional(readOnly = true)
    public PricePreviewResponse previewWholesalePrice(Long productId, PricePreviewRequest request) {
        Product product = productRepository.findByIdWithDetails(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));

        if (product.getProductStatus() != ProductStatus.ACTIVE
                || !product.getCategory().isActive()
                || product.getSupplier().getVerificationStatus() != VerificationStatus.APPROVED) {
            throw new ResourceNotFoundException("Product is not publicly available for wholesale preview");
        }

        if (request.getUnit() != null && request.getUnit() != product.getBaseUnit()) {
            throw new BadRequestException(
                    "Invalid unit '" + request.getUnit() + "'. Product is sold in " + product.getBaseUnit());
        }

        BigDecimal qty = request.getQuantity().setScale(3, RoundingMode.HALF_UP);
        BigDecimal moq = product.getMinimumOrderQuantity().setScale(3, RoundingMode.HALF_UP);
        BigDecimal increment = product.getQuantityIncrement().setScale(3, RoundingMode.HALF_UP);

        if (qty.compareTo(moq) < 0) {
            throw new BadRequestException(
                    "Minimum order quantity is " + moq.stripTrailingZeros().toPlainString() + " " + product.getBaseUnit());
        }

        long offsetScaled = qty.subtract(moq).multiply(STEP_TOLERANCE_SCALE).longValueExact();
        long incScaled = increment.multiply(STEP_TOLERANCE_SCALE).longValueExact();
        if (incScaled > 0 && offsetScaled % incScaled != 0) {
            throw new BadRequestException(
                    "Quantity must increase in increments of " + increment.stripTrailingZeros().toPlainString()
                            + " starting from " + moq.stripTrailingZeros().toPlainString());
        }

        BigDecimal availableStock = inventoryBatchRepository.calculateSellableStock(
                product.getId(),
                LocalDate.now(ZoneOffset.UTC)
        );
        if (availableStock == null) {
            availableStock = BigDecimal.ZERO;
        }
        boolean available = availableStock.compareTo(qty) >= 0 && availableStock.compareTo(BigDecimal.ZERO) > 0;

        List<BulkPricing> applicableTiers = bulkPricingRepository.findApplicableTiers(
                product.getId(),
                qty,
                Instant.now()
        );
        BulkPricing matchedTier = applicableTiers.isEmpty() ? null : applicableTiers.get(0);

        BigDecimal basePrice = product.getBasePrice().setScale(2, RoundingMode.HALF_UP);
        BigDecimal appliedUnitPrice = matchedTier != null
                ? matchedTier.getPricePerUnit().setScale(2, RoundingMode.HALF_UP)
                : basePrice;

        BigDecimal totalPrice = appliedUnitPrice.multiply(qty).setScale(2, RoundingMode.HALF_UP);
        BigDecimal baseTotal = basePrice.multiply(qty).setScale(2, RoundingMode.HALF_UP);
        BigDecimal savings = baseTotal.subtract(totalPrice).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);

        return PricePreviewResponse.builder()
                .productId(product.getId())
                .productName(product.getName())
                .quantity(qty)
                .unit(product.getBaseUnit())
                .basePrice(basePrice)
                .appliedUnitPrice(appliedUnitPrice)
                .totalPrice(totalPrice)
                .savings(savings)
                .available(available)
                .availableStock(availableStock.setScale(3, RoundingMode.HALF_UP))
                .minimumOrderQuantity(moq)
                .quantityIncrement(increment)
                .appliedTierMinimumQuantity(matchedTier != null ? matchedTier.getMinimumQuantity() : null)
                .appliedTierMaximumQuantity(matchedTier != null ? matchedTier.getMaximumQuantity() : null)
                .priceSourceLabel(ARUN_PRICE_SOURCE)
                .build();
    }

    public void validateNoOverlappingTiers(List<BulkPricingTierRequest> tiers) {
        if (tiers == null || tiers.isEmpty()) {
            return;
        }
        List<BulkPricingTierRequest> activeSorted = tiers.stream()
                .filter(t -> t.getActive() == null || t.getActive())
                .sorted(Comparator.comparing(BulkPricingTierRequest::getMinimumQuantity))
                .toList();

        for (int i = 0; i < activeSorted.size(); i++) {
            BulkPricingTierRequest cur = activeSorted.get(i);
            if (cur.getMaximumQuantity() != null
                    && cur.getMaximumQuantity().compareTo(cur.getMinimumQuantity()) < 0) {
                throw new BadRequestException("Tier maximumQuantity must be greater than or equal to minimumQuantity");
            }
            if (cur.getPricePerUnit() == null || cur.getPricePerUnit().compareTo(BigDecimal.ZERO) <= 0) {
                throw new BadRequestException("Tier pricePerUnit must be positive");
            }
            if (i > 0) {
                BulkPricingTierRequest prev = activeSorted.get(i - 1);
                if (prev.getMaximumQuantity() == null
                        || prev.getMaximumQuantity().compareTo(cur.getMinimumQuantity()) >= 0) {
                    throw new BadRequestException(
                            "Overlapping bulk pricing quantity range around "
                                    + cur.getMinimumQuantity().stripTrailingZeros().toPlainString());
                }
            }
        }
    }

    private Product findAccessibleProduct(Long productId, Long requiredSupplierId) {
        Product product = productRepository.findByIdWithDetails(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
        if (requiredSupplierId != null && !product.getSupplier().getId().equals(requiredSupplierId)) {
            throw new ForbiddenActionException("You can only modify pricing for your own products");
        }
        return product;
    }

    private MarketPriceItemDto buildMarketPriceItem(Product product, PriceHistory latest) {
        BigDecimal currentPrice = product.getBasePrice().setScale(2, RoundingMode.HALF_UP);
        BigDecimal previousPrice = latest != null ? latest.getOldPrice() : null;
        BigDecimal change = latest != null ? latest.getPriceDifference() : null;
        BigDecimal pct = null;
        if (previousPrice != null && previousPrice.compareTo(BigDecimal.ZERO) > 0 && change != null) {
            pct = change.multiply(BigDecimal.valueOf(100)).divide(previousPrice, 2, RoundingMode.HALF_UP);
        }
        int cmp = change != null ? change.compareTo(BigDecimal.ZERO) : 0;
        String trend = change == null ? "NO_HISTORY" : (cmp > 0 ? "UP" : (cmp < 0 ? "DOWN" : "UNCHANGED"));

        return MarketPriceItemDto.builder()
                .productId(product.getId())
                .productName(product.getName())
                .slug(product.getSlug())
                .sku(product.getSku())
                .categoryId(product.getCategory().getId())
                .categoryName(product.getCategory().getName())
                .categorySlug(product.getCategory().getSlug())
                .supplierName(product.getSupplier().getSupplierName())
                .unit(product.getBaseUnit())
                .currentPrice(currentPrice)
                .previousPrice(previousPrice)
                .priceChange(change)
                .priceChangePercent(pct)
                .trend(trend)
                .lastUpdatedAt(latest != null ? latest.getEffectiveAt() : product.getUpdatedAt())
                .priceSourceLabel(ARUN_PRICE_SOURCE)
                .demonstrationData(false)
                .build();
    }

    private PriceHistoryPointDto toHistoryDto(PriceHistory h) {
        BigDecimal diff = h.getPriceDifference() != null
                ? h.getPriceDifference()
                : h.getNewPrice().subtract(h.getOldPrice()).setScale(2, RoundingMode.HALF_UP);
        BigDecimal pct = BigDecimal.ZERO;
        if (h.getOldPrice().compareTo(BigDecimal.ZERO) > 0) {
            pct = diff.multiply(BigDecimal.valueOf(100)).divide(h.getOldPrice(), 2, RoundingMode.HALF_UP);
        }
        return PriceHistoryPointDto.builder()
                .id(h.getId())
                .oldPrice(h.getOldPrice())
                .newPrice(h.getNewPrice())
                .effectiveAt(h.getEffectiveAt())
                .reason(h.getReason())
                .changeAmount(diff)
                .changePercent(pct)
                .build();
    }
}
