package com.freshbulk.service;

import com.freshbulk.dto.market.MarketPriceItemDto;
import com.freshbulk.dto.market.PriceHistoryPointDto;
import com.freshbulk.dto.product.ProductFilterParams;
import com.freshbulk.entity.PriceHistory;
import com.freshbulk.entity.Product;
import com.freshbulk.repository.PriceHistoryRepository;
import com.freshbulk.repository.ProductRepository;
import com.freshbulk.specification.ProductSpecification;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Read-only service exposing FreshBulk catalogue prices and recorded price history.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MarketPriceService {

    public static final String PRICE_SOURCE_LABEL = "FreshBulk catalogue price (demonstration data)";

    private static final Map<String, Sort> PRICE_SORT_WHITELIST = Map.of(
            "name,asc", Sort.by(Sort.Order.asc("name"), Sort.Order.asc("id")),
            "name,desc", Sort.by(Sort.Order.desc("name"), Sort.Order.asc("id")),
            "price,asc", Sort.by(Sort.Order.asc("basePrice"), Sort.Order.asc("id")),
            "price,desc", Sort.by(Sort.Order.desc("basePrice"), Sort.Order.asc("id"))
    );

    private final ProductRepository productRepository;
    private final PriceHistoryRepository priceHistoryRepository;
    private final CategoryQueryService categoryQueryService;
    private final ProductQueryService productQueryService;

    public List<MarketPriceItemDto> getTodayCataloguePrices(String query, String categorySlug, String sortParam) {
        ProductFilterParams filters = ProductFilterParams.builder()
                .query(query)
                .categorySlug(categorySlug)
                .build();

        List<Long> categoryIds = categoryQueryService.resolveCategoryAndSubtreeIds(categorySlug);
        Sort sort = PRICE_SORT_WHITELIST.getOrDefault(
                StringUtils.hasText(sortParam) ? sortParam.trim().toLowerCase(Locale.ROOT) : "name,asc",
                PRICE_SORT_WHITELIST.get("name,asc")
        );

        List<Product> products = productRepository.findAll(
                ProductSpecification.publicCatalogue(filters, categoryIds),
                sort
        );
        if (products.isEmpty()) {
            return List.of();
        }

        List<Long> productIds = products.stream().map(Product::getId).toList();
        Map<Long, PriceHistory> latestHistoryByProduct = new HashMap<>();
        for (PriceHistory entry : priceHistoryRepository.findLatestForProducts(productIds)) {
            latestHistoryByProduct.putIfAbsent(entry.getProduct().getId(), entry);
        }

        return products.stream()
                .map(product -> toMarketPriceDto(product, latestHistoryByProduct.get(product.getId())))
                .toList();
    }

    public List<PriceHistoryPointDto> getProductPriceHistory(String slug, Integer days) {
        Product product = productQueryService.findPublicActiveProductOrThrow(slug);
        List<PriceHistory> entries;

        if (days != null && days > 0) {
            Instant since = Instant.now().minus(days, ChronoUnit.DAYS);
            entries = priceHistoryRepository.findByProductIdAndEffectiveAtGreaterThanEqualOrderByEffectiveAtAsc(
                    product.getId(),
                    since
            );
        } else {
            List<PriceHistory> descEntries = priceHistoryRepository.findByProductIdOrderByEffectiveAtDesc(product.getId());
            entries = new java.util.ArrayList<>(descEntries);
            Collections.reverse(entries);
        }

        return entries.stream()
                .map(this::toHistoryPointDto)
                .toList();
    }

    private MarketPriceItemDto toMarketPriceDto(Product product, PriceHistory latest) {
        BigDecimal currentPrice = product.getBasePrice();
        BigDecimal previousPrice = null;
        BigDecimal priceChange = null;
        BigDecimal priceChangePercent = null;
        String trend = "NO_HISTORY";
        Instant lastUpdated = product.getUpdatedAt();

        if (latest != null) {
            previousPrice = latest.getOldPrice();
            priceChange = currentPrice.subtract(previousPrice).setScale(2, RoundingMode.HALF_UP);
            if (previousPrice.compareTo(BigDecimal.ZERO) > 0) {
                priceChangePercent = priceChange
                        .multiply(BigDecimal.valueOf(100))
                        .divide(previousPrice, 2, RoundingMode.HALF_UP);
            }
            int cmp = priceChange.compareTo(BigDecimal.ZERO);
            trend = cmp > 0 ? "UP" : (cmp < 0 ? "DOWN" : "UNCHANGED");
            if (latest.getEffectiveAt() != null) {
                lastUpdated = latest.getEffectiveAt();
            }
        }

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
                .priceChange(priceChange)
                .priceChangePercent(priceChangePercent)
                .trend(trend)
                .lastUpdatedAt(lastUpdated)
                .priceSourceLabel(latest != null && PricingManagementService.ARUN_PRICE_SOURCE.equals(latest.getPriceSource())
                        ? PricingManagementService.ARUN_PRICE_SOURCE
                        : PRICE_SOURCE_LABEL)
                .demonstrationData(latest == null || !PricingManagementService.ARUN_PRICE_SOURCE.equals(latest.getPriceSource()))
                .build();
    }

    private PriceHistoryPointDto toHistoryPointDto(PriceHistory history) {
        BigDecimal changeAmount = history.getNewPrice()
                .subtract(history.getOldPrice())
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal changePercent = BigDecimal.ZERO;
        if (history.getOldPrice().compareTo(BigDecimal.ZERO) > 0) {
            changePercent = changeAmount
                    .multiply(BigDecimal.valueOf(100))
                    .divide(history.getOldPrice(), 2, RoundingMode.HALF_UP);
        }

        return PriceHistoryPointDto.builder()
                .id(history.getId())
                .oldPrice(history.getOldPrice())
                .newPrice(history.getNewPrice())
                .effectiveAt(history.getEffectiveAt())
                .reason(history.getReason())
                .changeAmount(changeAmount)
                .changePercent(changePercent)
                .build();
    }
}
