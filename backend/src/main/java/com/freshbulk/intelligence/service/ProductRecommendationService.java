package com.freshbulk.intelligence.service;

import com.freshbulk.analytics.dto.AnalyticsDtos;
import com.freshbulk.analytics.service.UnitNormalizationUtil;
import com.freshbulk.entity.Order;
import com.freshbulk.entity.OrderItem;
import com.freshbulk.entity.Product;
import com.freshbulk.enums.OrderStatus;
import com.freshbulk.enums.ProductStatus;
import com.freshbulk.repository.InventoryBatchRepository;
import com.freshbulk.repository.OrderItemRepository;
import com.freshbulk.repository.OrderRepository;
import com.freshbulk.repository.ProductRepository;
import com.freshbulk.service.BusinessSettingsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

/**
 * Generates RBAC-scoped wholesale product recommendations using customer purchase affinity
 * and active in-stock wholesale products.
 */
@Service
@RequiredArgsConstructor
public class ProductRecommendationService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final ProductRepository productRepository;
    private final InventoryBatchRepository batchRepository;
    private final BusinessSettingsService settingsService;

    @Transactional(readOnly = true)
    public List<AnalyticsDtos.RecommendationItemDto> getCustomerRecommendations(Long customerUserId, int limit) {
        LocalDate today = LocalDate.now(settingsService.getConfiguredZone());
        Map<Long, Integer> freqByProduct = new HashMap<>();
        Set<Long> preferredCategories = new HashSet<>();

        for (Order o : orderRepository.findByCustomerId(customerUserId)) {
            if (o.getOrderStatus() == OrderStatus.CANCELLED || o.getOrderStatus() == OrderStatus.REJECTED) continue;
            for (OrderItem item : orderItemRepository.findByOrderIdOrderByIdAsc(o.getId())) {
                Product p = item.getProduct();
                if (p == null) continue;
                freqByProduct.merge(p.getId(), 1, Integer::sum);
                if (p.getCategory() != null) {
                    preferredCategories.add(p.getCategory().getId());
                }
            }
        }

        List<AnalyticsDtos.RecommendationItemDto> recommendations = new ArrayList<>();
        for (Product p : productRepository.findByProductStatus(ProductStatus.ACTIVE)) {
            BigDecimal sellableRaw = batchRepository.calculateSellableStock(p.getId(), today);
            BigDecimal availKg = UnitNormalizationUtil.toKilograms(
                    sellableRaw != null ? sellableRaw : BigDecimal.ZERO, p.getInventoryUnit(), p);
            if (availKg.compareTo(BigDecimal.ZERO) <= 0) continue;

            int orderedCount = freqByProduct.getOrDefault(p.getId(), 0);
            boolean sameCat = p.getCategory() != null && preferredCategories.contains(p.getCategory().getId());

            String reason;
            double score;
            if (orderedCount >= 2) {
                reason = "Frequent wholesale reorder (" + orderedCount + " past orders)";
                score = 92.0 + Math.min(7.0, orderedCount);
            } else if (orderedCount == 1) {
                reason = "Previously ordered fresh item available in stock";
                score = 84.0;
            } else if (sameCat) {
                reason = "Matches your preferred category (" + p.getCategory().getName() + ")";
                score = 76.0;
            } else if (p.isFeatured()) {
                reason = "Featured seasonal mandi wholesale arrival";
                score = 70.0;
            } else {
                reason = "Available wholesale stock";
                score = 60.0;
            }

            recommendations.add(AnalyticsDtos.RecommendationItemDto.builder()
                    .productId(p.getId())
                    .productName(p.getName())
                    .sku(p.getSku())
                    .categoryName(p.getCategory() != null ? p.getCategory().getName() : "Vegetables")
                    .currentPrice(p.getBasePrice())
                    .minimumOrderQuantity(p.getMinimumOrderQuantity())
                    .sellingUnit(p.getInventoryUnit().name())
                    .availableStockKg(availKg)
                    .reason(reason)
                    .confidenceScore(BigDecimal.valueOf(score).setScale(2, RoundingMode.HALF_UP))
                    .build());
        }

        recommendations.sort(Comparator.comparing(AnalyticsDtos.RecommendationItemDto::getConfidenceScore).reversed());
        return recommendations.stream().limit(Math.max(1, limit)).toList();
    }
}
