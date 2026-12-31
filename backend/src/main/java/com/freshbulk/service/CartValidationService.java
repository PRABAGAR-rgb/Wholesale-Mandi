package com.freshbulk.service;

import com.freshbulk.config.OrderProperties;
import com.freshbulk.dto.cart.CartItemDto;
import com.freshbulk.entity.BulkPricing;
import com.freshbulk.entity.Product;
import com.freshbulk.entity.ProductImage;
import com.freshbulk.enums.AccountStatus;
import com.freshbulk.enums.ProductStatus;
import com.freshbulk.enums.ProductUnit;
import com.freshbulk.enums.VerificationStatus;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.repository.BulkPricingRepository;
import com.freshbulk.repository.InventoryBatchRepository;
import com.freshbulk.repository.ProductImageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Authoritative wholesale validation, stock availability, Phase 5 tier pricing, and line-tax calculator
 * shared across persistent carts, checkout quotes, order placement, and reorder.
 */
@Service
@RequiredArgsConstructor
public class CartValidationService {

    private final InventoryBatchRepository inventoryBatchRepository;
    private final BulkPricingRepository bulkPricingRepository;
    private final ProductImageRepository productImageRepository;
    private final OrderProperties orderProperties;

    public boolean isProductOrderable(Product product) {
        if (product == null) {
            return false;
        }
        boolean statusOk = product.getProductStatus() == ProductStatus.ACTIVE
                || product.getProductStatus() == ProductStatus.APPROVED;
        boolean categoryOk = product.getCategory() != null && product.getCategory().isActive();
        boolean supplierOk = product.getSupplier() != null
                && product.getSupplier().getVerificationStatus() == VerificationStatus.APPROVED
                && product.getSupplier().getUser() != null
                && product.getSupplier().getUser().getAccountStatus() == AccountStatus.ACTIVE;
        return statusOk && categoryOk && supplierOk;
    }

    public void validateQuantityRules(Product product, BigDecimal rawQuantity, ProductUnit requestedUnit) {
        if (!isProductOrderable(product)) {
            throw new BadRequestException(product.getName() + " is not currently available for wholesale ordering");
        }
        if (requestedUnit != null && requestedUnit != product.getBaseUnit()) {
            throw new BadRequestException("Invalid selling unit " + requestedUnit
                    + " for " + product.getName() + "; expected " + product.getBaseUnit());
        }
        if (rawQuantity == null || rawQuantity.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Quantity must be greater than zero");
        }

        BigDecimal qty = rawQuantity.setScale(3, RoundingMode.HALF_UP);
        BigDecimal moq = product.getMinimumOrderQuantity().setScale(3, RoundingMode.HALF_UP);
        BigDecimal increment = product.getQuantityIncrement().setScale(3, RoundingMode.HALF_UP);

        if (qty.compareTo(moq) < 0) {
            throw new BadRequestException(product.getName() + " requires a minimum order quantity of "
                    + moq.stripTrailingZeros().toPlainString() + " " + product.getBaseUnit());
        }

        BigDecimal diff = qty.subtract(moq);
        BigDecimal remainder = diff.remainder(increment);
        if (remainder.abs().compareTo(new BigDecimal("0.0005")) > 0
                && increment.subtract(remainder.abs()).compareTo(new BigDecimal("0.0005")) > 0) {
            throw new BadRequestException("Quantity for " + product.getName()
                    + " must increase from MOQ (" + moq.stripTrailingZeros().toPlainString()
                    + ") in increments of " + increment.stripTrailingZeros().toPlainString()
                    + " " + product.getBaseUnit());
        }
    }

    public void validateQuantityAndStock(Product product, BigDecimal rawQuantity, ProductUnit requestedUnit, BigDecimal availableStock) {
        validateQuantityRules(product, rawQuantity, requestedUnit);
        BigDecimal qty = rawQuantity.setScale(3, RoundingMode.HALF_UP);
        BigDecimal safeStock = availableStock != null ? availableStock.setScale(3, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        if (safeStock.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException(product.getName() + " is currently out of stock");
        }
        if (qty.compareTo(safeStock) > 0) {
            throw new BadRequestException("Requested quantity (" + qty.stripTrailingZeros().toPlainString()
                    + ") for " + product.getName() + " exceeds available stock ("
                    + safeStock.stripTrailingZeros().toPlainString() + " " + product.getBaseUnit() + ")");
        }
    }

    public BigDecimal getCurrentSellableStock(Long productId) {
        LocalDate todayIst = LocalDate.now(ZoneId.of(orderProperties.getBusinessTimezone()));
        BigDecimal stock = inventoryBatchRepository.calculateSellableStock(productId, todayIst);
        return stock != null ? stock.setScale(3, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(3, RoundingMode.HALF_UP);
    }

    public Map<Long, BigDecimal> loadSellableStockMap(List<Long> productIds) {
        Map<Long, BigDecimal> result = new HashMap<>();
        if (productIds == null || productIds.isEmpty()) {
            return result;
        }
        LocalDate todayIst = LocalDate.now(ZoneId.of(orderProperties.getBusinessTimezone()));
        for (Object[] row : inventoryBatchRepository.calculateSellableStockForProducts(productIds, todayIst)) {
            Long id = ((Number) row[0]).longValue();
            BigDecimal qty = row[1] != null ? new BigDecimal(row[1].toString()).setScale(3, RoundingMode.HALF_UP) : BigDecimal.ZERO;
            result.put(id, qty);
        }
        return result;
    }

    public Map<Long, List<BulkPricing>> loadActiveTiersMap(List<Long> productIds, Instant asOf) {
        Map<Long, List<BulkPricing>> map = new HashMap<>();
        if (productIds == null || productIds.isEmpty()) {
            return map;
        }
        for (BulkPricing bp : bulkPricingRepository.findCurrentActiveTiersForProducts(productIds, asOf)) {
            map.computeIfAbsent(bp.getProduct().getId(), k -> new java.util.ArrayList<>()).add(bp);
        }
        return map;
    }

    public Map<Long, String> loadPrimaryImagesMap(List<Long> productIds) {
        Map<Long, String> map = new HashMap<>();
        if (productIds == null || productIds.isEmpty()) {
            return map;
        }
        for (ProductImage img : productImageRepository.findByProductIdInOrderByDisplayOrderAsc(productIds)) {
            Long pid = img.getProduct().getId();
            if (img.isPrimary() || !map.containsKey(pid)) {
                map.put(pid, img.getImageUrl());
            }
        }
        return map;
    }

    public CartItemDto evaluateCartLine(
            Long cartItemId,
            Product product,
            BigDecimal rawQuantity,
            BigDecimal availableStock,
            List<BulkPricing> activeTiers,
            String primaryImageUrl
    ) {
        BigDecimal qty = rawQuantity.setScale(3, RoundingMode.HALF_UP);
        BigDecimal baseUnitPrice = product.getBasePrice().setScale(2, RoundingMode.HALF_UP);
        BulkPricing matchedTier = findApplicableTier(activeTiers, qty);
        BigDecimal applicableUnitPrice = matchedTier != null
                ? matchedTier.getPricePerUnit().setScale(2, RoundingMode.HALF_UP)
                : baseUnitPrice;

        BigDecimal lineBaseAmount = baseUnitPrice.multiply(qty).setScale(2, RoundingMode.HALF_UP);
        BigDecimal lineSubtotal = applicableUnitPrice.multiply(qty).setScale(2, RoundingMode.HALF_UP);
        BigDecimal lineDiscountAmount = lineBaseAmount.subtract(lineSubtotal).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);

        BigDecimal taxRate = product.getTaxRate() != null
                ? product.getTaxRate().setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal lineTaxAmount = taxRate.compareTo(BigDecimal.ZERO) > 0
                ? lineSubtotal.multiply(taxRate).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal lineTotalWithTax = lineSubtotal.add(lineTaxAmount).setScale(2, RoundingMode.HALF_UP);

        BigDecimal safeStock = availableStock != null ? availableStock.setScale(3, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(3, RoundingMode.HALF_UP);

        boolean available = true;
        String availabilityStatus = "IN_STOCK";
        String availabilityMessage = null;

        if (!isProductOrderable(product)) {
            available = false;
            availabilityStatus = "UNAVAILABLE";
            availabilityMessage = product.getName() + " is no longer available for sale.";
        } else if (safeStock.compareTo(BigDecimal.ZERO) <= 0) {
            available = false;
            availabilityStatus = "OUT_OF_STOCK";
            availabilityMessage = product.getName() + " is currently out of stock.";
        } else if (qty.compareTo(safeStock) > 0) {
            available = false;
            availabilityStatus = "INSUFFICIENT_STOCK";
            availabilityMessage = "Only " + safeStock.stripTrailingZeros().toPlainString()
                    + " " + product.getBaseUnit() + " available for " + product.getName() + ".";
        } else {
            try {
                validateQuantityRules(product, qty, product.getBaseUnit());
            } catch (BadRequestException ex) {
                available = false;
                availabilityStatus = "INVALID_QUANTITY";
                availabilityMessage = ex.getMessage();
            }
        }

        return CartItemDto.builder()
                .id(cartItemId)
                .productId(product.getId())
                .productName(product.getName())
                .slug(product.getSlug())
                .sku(product.getSku())
                .categoryName(product.getCategory().getName())
                .categorySlug(product.getCategory().getSlug())
                .supplierId(product.getSupplier().getId())
                .supplierName(product.getSupplier().getSupplierName())
                .primaryImageUrl(primaryImageUrl)
                .sellingUnit(product.getBaseUnit())
                .qualityGrade(product.getQualityGrade())
                .quantity(qty)
                .minimumOrderQuantity(product.getMinimumOrderQuantity())
                .quantityIncrement(product.getQuantityIncrement())
                .baseUnitPrice(baseUnitPrice)
                .applicableUnitPrice(applicableUnitPrice)
                .appliedTierMinimumQuantity(matchedTier != null ? matchedTier.getMinimumQuantity() : null)
                .appliedTierMaximumQuantity(matchedTier != null ? matchedTier.getMaximumQuantity() : null)
                .lineBaseAmount(lineBaseAmount)
                .lineDiscountAmount(lineDiscountAmount)
                .lineSubtotal(lineSubtotal)
                .taxRate(taxRate)
                .lineTaxAmount(lineTaxAmount)
                .lineTotalWithTax(lineTotalWithTax)
                .availableStock(safeStock)
                .available(available)
                .availabilityStatus(availabilityStatus)
                .availabilityMessage(availabilityMessage)
                .build();
    }

    private BulkPricing findApplicableTier(List<BulkPricing> tiers, BigDecimal quantity) {
        if (tiers == null || tiers.isEmpty()) {
            return null;
        }
        return tiers.stream()
                .filter(bp -> bp.getMinimumQuantity().compareTo(quantity) <= 0
                        && (bp.getMaximumQuantity() == null || bp.getMaximumQuantity().compareTo(quantity) >= 0))
                .max(Comparator.comparing(BulkPricing::getMinimumQuantity))
                .orElse(null);
    }
}
