package com.freshbulk.analytics.controller;

import com.freshbulk.analytics.dto.AnalyticsDtos;
import com.freshbulk.analytics.service.UnitNormalizationUtil;
import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.erp.PurchaseDtos;
import com.freshbulk.entity.*;
import com.freshbulk.enums.DeliveryStatus;
import com.freshbulk.enums.OrderStatus;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.intelligence.service.ProductRecommendationService;
import com.freshbulk.repository.*;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.BusinessSettingsService;
import com.freshbulk.service.SupplierPerformanceService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

/**
 * Strictly self-scoped analytics and recommendations for Customer, Supplier, and Delivery Partner roles.
 */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class RoleAnalyticsController {

    private final CustomerProfileRepository customerProfileRepository;
    private final CustomerLedgerEntryRepository customerLedgerRepository;
    private final SupplierProfileRepository supplierProfileRepository;
    private final DeliveryPartnerProfileRepository deliveryPartnerRepository;
    private final DeliveryRepository deliveryRepository;
    private final DeliveryOtpRepository otpRepository;
    private final CodCollectionRepository codCollectionRepository;
    private final CodSettlementRepository codSettlementRepository;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final SupplierPerformanceService supplierPerformanceService;
    private final ProductRecommendationService recommendationService;
    private final BusinessSettingsService settingsService;

    @GetMapping("/customer/analytics/my-purchases")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<AnalyticsDtos.CustomerSelfAnalyticsDto>> getCustomerSelfAnalytics() {
        Long userId = SecurityUtils.getCurrentUserId();
        CustomerProfile profile = customerProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found"));

        ZoneId zone = settingsService.getConfiguredZone();
        List<Order> orders = orderRepository.findByCustomerId(userId).stream()
                .filter(o -> o.getOrderStatus() != OrderStatus.CANCELLED && o.getOrderStatus() != OrderStatus.REJECTED)
                .toList();

        BigDecimal totalSpend = BigDecimal.ZERO;
        BigDecimal totalKg = BigDecimal.ZERO;
        BigDecimal savings = BigDecimal.ZERO;
        Map<Long, CatAcc> catMap = new HashMap<>();
        Map<LocalDate, BigDecimal> dailyMap = new TreeMap<>();

        for (Order o : orders) {
            totalSpend = totalSpend.add(o.getTotalAmount());
            totalKg = totalKg.add(o.getTotalWeightKg());
            savings = savings.add(o.getDiscountAmount());
            LocalDate d = o.getPlacedAt().atZone(zone).toLocalDate();
            dailyMap.merge(d, o.getTotalAmount(), BigDecimal::add);

            for (OrderItem item : orderItemRepository.findByOrderIdOrderByIdAsc(o.getId())) {
                Product p = item.getProduct();
                Category c = p != null ? p.getCategory() : null;
                Long cid = c != null ? c.getId() : 0L;
                String cname = c != null ? c.getName() : "Vegetables";
                BigDecimal lineNet = item.getUnitPrice().multiply(item.getQuantity()).subtract(item.getDiscountAmount());
                BigDecimal lineKg = UnitNormalizationUtil.toKilograms(item.getQuantity(), item.getUnit(), p);
                catMap.merge(cid, new CatAcc(cid, cname, lineNet, lineKg, 1),
                        (a, b) -> new CatAcc(a.id, a.name, a.rev.add(b.rev), a.kg.add(b.kg), a.cnt + b.cnt));
            }
        }

        BigDecimal aov = orders.isEmpty() ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : totalSpend.divide(BigDecimal.valueOf(orders.size()), 2, RoundingMode.HALF_UP);
        BigDecimal creditLimit = profile.getCreditLimit() != null ? profile.getCreditLimit() : BigDecimal.ZERO;
        BigDecimal creditUsed = customerLedgerRepository.calculateOutstandingBalance(profile.getId());
        if (creditUsed == null) creditUsed = BigDecimal.ZERO;
        BigDecimal availCredit = creditLimit.subtract(creditUsed).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);

        final BigDecimal totalRef = totalSpend;
        List<AnalyticsDtos.CategoryBreakdownPoint> topCats = catMap.values().stream()
                .sorted(Comparator.comparing((CatAcc c) -> c.rev).reversed())
                .limit(6)
                .map(c -> AnalyticsDtos.CategoryBreakdownPoint.builder()
                        .categoryId(c.id)
                        .categoryName(c.name)
                        .revenue(c.rev.setScale(2, RoundingMode.HALF_UP))
                        .volumeKg(c.kg.setScale(3, RoundingMode.HALF_UP))
                        .orderCount(c.cnt)
                        .sharePct(UnitNormalizationUtil.safeDividePct(c.rev, totalRef))
                        .build())
                .toList();

        return ResponseEntity.ok(ApiResponse.ok(AnalyticsDtos.CustomerSelfAnalyticsDto.builder()
                .businessName(profile.getBusinessName())
                .totalOrders(orders.size())
                .totalSpend(totalSpend.setScale(2, RoundingMode.HALF_UP))
                .totalVolumeKg(totalKg.setScale(3, RoundingMode.HALF_UP))
                .averageOrderValue(aov)
                .bulkSavingsEstimated(savings.setScale(2, RoundingMode.HALF_UP))
                .creditLimit(creditLimit.setScale(2, RoundingMode.HALF_UP))
                .creditUsed(creditUsed.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP))
                .availableCredit(availCredit)
                .topCategories(topCats)
                .monthlySpendTrend(dailyMap.entrySet().stream().map(e -> AnalyticsDtos.DailyTrendPoint.builder()
                        .date(e.getKey())
                        .grossSales(e.getValue().setScale(2, RoundingMode.HALF_UP))
                        .netSales(e.getValue().setScale(2, RoundingMode.HALF_UP))
                        .netProfit(BigDecimal.ZERO)
                        .orderCount(1)
                        .volumeKg(BigDecimal.ZERO)
                        .build()).toList())
                .build()));
    }

    @GetMapping("/customer/recommendations")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ApiResponse<List<AnalyticsDtos.RecommendationItemDto>>> getRecommendations(
            @RequestParam(defaultValue = "8") int limit
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                recommendationService.getCustomerRecommendations(SecurityUtils.getCurrentUserId(), limit)));
    }

    @GetMapping("/supplier/analytics/my-performance")
    @PreAuthorize("hasRole('SUPPLIER')")
    public ResponseEntity<ApiResponse<PurchaseDtos.SupplierPerformanceDto>> getSupplierPerformance() {
        SupplierProfile sp = supplierProfileRepository.findByUserId(SecurityUtils.getCurrentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Supplier profile not found"));
        return ResponseEntity.ok(ApiResponse.ok(supplierPerformanceService.calculateSupplierPerformance(sp.getId())));
    }

    @GetMapping("/delivery-partner/analytics/my-performance")
    @PreAuthorize("hasRole('DELIVERY_PARTNER')")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<AnalyticsDtos.DeliveryPartnerSelfAnalyticsDto>> getDeliveryPartnerSelfAnalytics() {
        DeliveryPartnerProfile partner = deliveryPartnerRepository.findByUserId(SecurityUtils.getCurrentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Delivery partner profile not found"));

        List<Delivery> deliveries = deliveryRepository.findAll().stream()
                .filter(d -> d.getDeliveryPartner() != null && d.getDeliveryPartner().getId().equals(partner.getId()))
                .toList();

        int completed = 0;
        int failed = 0;
        int onTime = 0;
        int otpVerified = 0;
        for (Delivery d : deliveries) {
            if (d.getDeliveryStatus() == DeliveryStatus.DELIVERED) {
                completed++;
                if (d.getEstimatedDeliveryTime() == null || d.getDeliveredAt() == null
                        || !d.getDeliveredAt().isAfter(d.getEstimatedDeliveryTime())) {
                    onTime++;
                }
                if (otpRepository.findTopByDeliveryIdOrderByCreatedAtDesc(d.getId()).map(o -> o.getConsumedAt() != null).orElse(false)) {
                    otpVerified++;
                }
            } else if (d.getDeliveryStatus() == DeliveryStatus.FAILED || d.getDeliveryStatus() == DeliveryStatus.DELIVERY_FAILED) {
                failed++;
            }
        }

        BigDecimal codCollected = codCollectionRepository.findAll().stream()
                .filter(c -> c.getDeliveryPartner() != null && c.getDeliveryPartner().getId().equals(partner.getId()))
                .map(CodCollection::getCollectedAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
        BigDecimal codPending = codCollectionRepository.sumUnsettledAmountByPartner(partner.getId());
        if (codPending == null) codPending = BigDecimal.ZERO;
        BigDecimal codSettled = codCollected.subtract(codPending).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);

        return ResponseEntity.ok(ApiResponse.ok(AnalyticsDtos.DeliveryPartnerSelfAnalyticsDto.builder()
                .partnerName(partner.getUser() != null ? partner.getUser().getFullName() : "Delivery Partner")
                .assignedDeliveries(deliveries.size())
                .completedDeliveries(completed)
                .failedDeliveries(failed)
                .onTimeRatePct(completed > 0 ? BigDecimal.valueOf(onTime * 100.0 / completed).setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO)
                .otpVerifiedPct(completed > 0 ? BigDecimal.valueOf(otpVerified * 100.0 / completed).setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO)
                .codCollectedTotal(codCollected)
                .codSettledTotal(codSettled)
                .codPendingTotal(codPending.setScale(2, RoundingMode.HALF_UP))
                .build()));
    }

    private record CatAcc(Long id, String name, BigDecimal rev, BigDecimal kg, int cnt) {}
}
