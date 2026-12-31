package com.freshbulk.intelligence.service;

import com.freshbulk.analytics.service.UnitNormalizationUtil;
import com.freshbulk.dto.erp.PurchaseDtos;
import com.freshbulk.entity.*;
import com.freshbulk.enums.*;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.intelligence.dto.IntelligenceDtos;
import com.freshbulk.repository.*;
import com.freshbulk.service.BusinessSettingsService;
import com.freshbulk.service.PurchaseService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

/**
 * Generates human-reviewed wholesale replenishment suggestions based on sellable stock,
 * reserved stock, incoming open POs, expiring batches, and statistical demand velocity.
 * NEVER auto-places a Purchase Order without explicit Admin/Super Admin approval.
 */
@Service
@RequiredArgsConstructor
public class SmartReplenishmentService {

    private final ProductRepository productRepository;
    private final InventoryBatchRepository batchRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final PurchaseOrderItemRepository poItemRepository;
    private final DemandForecastRepository forecastRepository;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final ReplenishmentRecommendationRepository recommendationRepository;
    private final SupplierProfileRepository supplierRepository;
    private final PurchaseService purchaseService;
    private final BusinessSettingsService settingsService;

    @Transactional
    public List<IntelligenceDtos.ReplenishmentItemDto> generateRecommendations() {
        ZoneId zone = settingsService.getConfiguredZone();
        LocalDate today = LocalDate.now(zone);

        Map<Long, BigDecimal> incomingByProduct = computeIncomingPoQuantities();
        Map<Long, BigDecimal> recentDailySalesByProduct = computeRecentDailyAvgKg(today, zone);

        List<Product> products = productRepository.findByProductStatus(ProductStatus.ACTIVE);
        List<IntelligenceDtos.ReplenishmentItemDto> output = new ArrayList<>();

        for (Product p : products) {
            List<ReplenishmentRecommendation> existingPending = recommendationRepository
                    .findByProductIdAndStatusIn(p.getId(), List.of(ReplenishmentStatus.PENDING_REVIEW));
            if (!existingPending.isEmpty()) {
                output.add(toDto(existingPending.get(0)));
                continue;
            }

            BigDecimal sellableRaw = batchRepository.calculateSellableStock(p.getId(), today);
            BigDecimal availableKg = UnitNormalizationUtil.toKilograms(
                    sellableRaw != null ? sellableRaw : BigDecimal.ZERO, p.getInventoryUnit(), p);

            List<InventoryBatch> batches = batchRepository.findByProductIdOrderByExpiryDateAscReceivedDateAsc(p.getId());
            BigDecimal reservedKg = BigDecimal.ZERO;
            BigDecimal expiringSoonKg = BigDecimal.ZERO;
            for (InventoryBatch b : batches) {
                reservedKg = reservedKg.add(UnitNormalizationUtil.toKilograms(b.getReservedQuantity(), b.getUnitOfMeasure(), p));
                if (b.getBatchStatus() == BatchStatus.AVAILABLE && b.getExpiryDate() != null
                        && !b.getExpiryDate().isBefore(today) && !b.getExpiryDate().isAfter(today.plusDays(2))) {
                    expiringSoonKg = expiringSoonKg.add(UnitNormalizationUtil.toKilograms(b.getAvailableQuantity(), b.getUnitOfMeasure(), p));
                }
            }

            BigDecimal incomingKg = incomingByProduct.getOrDefault(p.getId(), BigDecimal.ZERO);
            BigDecimal forecastDaily = forecastRepository.findByProductIdAndTargetDateBetweenOrderByTargetDateAsc(
                            p.getId(), today.plusDays(1), today.plusDays(7)).stream()
                    .filter(f -> f.getDataQuality() != ForecastDataQuality.INSUFFICIENT_DATA)
                    .map(DemandForecast::getPredictedQuantityKg)
                    .findFirst()
                    .orElse(recentDailySalesByProduct.getOrDefault(p.getId(), BigDecimal.ZERO));

            BigDecimal lowThresholdKg = UnitNormalizationUtil.toKilograms(p.getLowStockThreshold(), p.getInventoryUnit(), p);
            int leadTimeDays = 2;
            BigDecimal safetyStockKg = forecastDaily.multiply(BigDecimal.valueOf(1.5)).max(lowThresholdKg).setScale(3, RoundingMode.HALF_UP);
            BigDecimal reorderPointKg = forecastDaily.multiply(BigDecimal.valueOf(leadTimeDays)).add(safetyStockKg).setScale(3, RoundingMode.HALF_UP);
            BigDecimal effectivePosition = availableKg.subtract(expiringSoonKg).add(incomingKg);

            if (effectivePosition.compareTo(reorderPointKg) >= 0 && availableKg.compareTo(lowThresholdKg) > 0) {
                continue;
            }

            BigDecimal targetCoverDays = BigDecimal.valueOf(4);
            BigDecimal rawSuggested = forecastDaily.multiply(targetCoverDays).add(safetyStockKg).subtract(effectivePosition);
            BigDecimal minBatch = p.getMinimumOrderQuantity() != null ? p.getMinimumOrderQuantity() : new BigDecimal("25.000");
            BigDecimal suggestedKg = rawSuggested.max(minBatch).setScale(3, RoundingMode.HALF_UP);

            BigDecimal unitCost = p.getBasePrice() != null
                    ? p.getBasePrice().multiply(new BigDecimal("0.82")).setScale(2, RoundingMode.HALF_UP)
                    : new BigDecimal("20.00");
            BigDecimal estTotal = suggestedKg.multiply(unitCost).setScale(2, RoundingMode.HALF_UP);
            String urgency = availableKg.compareTo(BigDecimal.ZERO) <= 0 ? "CRITICAL"
                    : (availableKg.compareTo(lowThresholdKg) <= 0 ? "HIGH" : "MEDIUM");

            ReplenishmentRecommendation rec = recommendationRepository.save(ReplenishmentRecommendation.builder()
                    .recommendationCode("REP-" + today + "-" + p.getId() + "-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase())
                    .product(p)
                    .preferredSupplier(p.getSupplier())
                    .recommendationDate(today)
                    .currentAvailableQtyKg(availableKg)
                    .reservedQtyKg(reservedKg.setScale(3, RoundingMode.HALF_UP))
                    .incomingPoQtyKg(incomingKg.setScale(3, RoundingMode.HALF_UP))
                    .expiringSoonQtyKg(expiringSoonKg.setScale(3, RoundingMode.HALF_UP))
                    .forecastDailyDemandKg(forecastDaily.setScale(3, RoundingMode.HALF_UP))
                    .leadTimeDays(leadTimeDays)
                    .safetyStockKg(safetyStockKg)
                    .reorderPointKg(reorderPointKg)
                    .suggestedOrderQtyKg(suggestedKg)
                    .estimatedUnitCost(unitCost)
                    .estimatedTotalCost(estTotal)
                    .urgencyLevel(urgency)
                    .status(ReplenishmentStatus.PENDING_REVIEW)
                    .rationale(String.format("Available %.2f kg (expiring %.2f kg, incoming %.2f kg) below ROP %.2f kg; requires manager review.",
                            availableKg, expiringSoonKg, incomingKg, reorderPointKg))
                    .build());
            output.add(toDto(rec));
        }

        if (output.isEmpty()) {
            return getRecommendations();
        }
        return output;
    }

    @Transactional(readOnly = true)
    public List<IntelligenceDtos.ReplenishmentItemDto> getRecommendations() {
        return recommendationRepository.findTop100ByOrderByRecommendationDateDescCreatedAtDesc()
                .stream().map(this::toDto).toList();
    }

    @Transactional
    public IntelligenceDtos.ReplenishmentItemDto approveAndOptionallyDraftPo(
            Long recommendationId,
            IntelligenceDtos.ApproveReplenishmentRequest req,
            Long actorUserId,
            HttpServletRequest httpRequest
    ) {
        ReplenishmentRecommendation rec = recommendationRepository.findById(recommendationId)
                .orElseThrow(() -> new ResourceNotFoundException("Replenishment recommendation not found: " + recommendationId));
        if (rec.getStatus() != ReplenishmentStatus.PENDING_REVIEW) {
            throw new BadRequestException("Recommendation has already been processed with status: " + rec.getStatus());
        }

        BigDecimal approvedQty = req.getOverrideQuantityKg() != null ? req.getOverrideQuantityKg() : rec.getSuggestedOrderQtyKg();
        SupplierProfile supplier = req.getSupplierId() != null
                ? supplierRepository.findById(req.getSupplierId())
                    .orElseThrow(() -> new ResourceNotFoundException("Supplier not found: " + req.getSupplierId()))
                : rec.getPreferredSupplier();

        rec.setApprovedOrderQtyKg(approvedQty);
        rec.setPreferredSupplier(supplier);
        rec.setReviewedBy(actorUserId);
        rec.setReviewedAt(Instant.now());
        rec.setReviewNotes(req.getReviewNotes());

        if (req.isCreateDraftPurchaseOrder() && supplier != null && supplier.getVerificationStatus() == VerificationStatus.APPROVED) {
            PurchaseDtos.PurchaseItemInput itemInput = new PurchaseDtos.PurchaseItemInput();
            itemInput.setProductId(rec.getProduct().getId());
            itemInput.setOrderedQuantity(approvedQty);
            itemInput.setPurchasingUnit(rec.getProduct().getInventoryUnit());
            itemInput.setUnitPurchasePrice(rec.getEstimatedUnitCost());
            itemInput.setQualityGrade(rec.getProduct().getQualityGrade());

            PurchaseDtos.CreatePurchaseRequest poReq = new PurchaseDtos.CreatePurchaseRequest();
            poReq.setSupplierId(supplier.getId());
            poReq.setPurchaseDate(LocalDate.now(settingsService.getConfiguredZone()));
            poReq.setExpectedDeliveryDate(LocalDate.now(settingsService.getConfiguredZone()).plusDays(rec.getLeadTimeDays()));
            poReq.setNotes("Created as DRAFT from approved smart replenishment " + rec.getRecommendationCode());
            poReq.setSubmitImmediately(false);
            poReq.setItems(List.of(itemInput));

            var draftPo = purchaseService.createPurchaseOrder(poReq, actorUserId, httpRequest);
            rec.setDraftPurchaseOrderId(draftPo.getId());
            rec.setStatus(ReplenishmentStatus.CONVERTED_TO_DRAFT_PO);
        } else {
            rec.setStatus(ReplenishmentStatus.APPROVED);
        }

        return toDto(recommendationRepository.save(rec));
    }

    @Transactional
    public IntelligenceDtos.ReplenishmentItemDto reject(Long recommendationId, IntelligenceDtos.RejectReplenishmentRequest req, Long actorUserId) {
        ReplenishmentRecommendation rec = recommendationRepository.findById(recommendationId)
                .orElseThrow(() -> new ResourceNotFoundException("Replenishment recommendation not found: " + recommendationId));
        if (rec.getStatus() != ReplenishmentStatus.PENDING_REVIEW) {
            throw new BadRequestException("Recommendation already processed: " + rec.getStatus());
        }
        rec.setStatus(ReplenishmentStatus.REJECTED);
        rec.setReviewedBy(actorUserId);
        rec.setReviewedAt(Instant.now());
        rec.setReviewNotes(req != null ? req.getReason() : "Rejected by manager");
        return toDto(recommendationRepository.save(rec));
    }

    private Map<Long, BigDecimal> computeIncomingPoQuantities() {
        Map<Long, BigDecimal> map = new HashMap<>();
        List<PurchaseOrder> openPos = purchaseOrderRepository.findAll().stream()
                .filter(po -> po.getPurchaseStatus() == PurchaseStatus.APPROVED
                        || po.getPurchaseStatus() == PurchaseStatus.SENT_TO_SUPPLIER
                        || po.getPurchaseStatus() == PurchaseStatus.PARTIALLY_RECEIVED)
                .toList();
        for (PurchaseOrder po : openPos) {
            for (PurchaseOrderItem item : poItemRepository.findByPurchaseOrderIdOrderByIdAsc(po.getId())) {
                BigDecimal remaining = item.getOrderedQuantity().subtract(item.getReceivedQuantity()).max(BigDecimal.ZERO);
                BigDecimal kg = UnitNormalizationUtil.toKilograms(remaining, item.getPurchasingUnit(), item.getProduct());
                map.merge(item.getProduct().getId(), kg, BigDecimal::add);
            }
        }
        return map;
    }

    private Map<Long, BigDecimal> computeRecentDailyAvgKg(LocalDate today, ZoneId zone) {
        Instant fromTs = today.minusDays(14).atStartOfDay(zone).toInstant();
        Instant toTs = today.plusDays(1).atStartOfDay(zone).toInstant();
        Map<Long, BigDecimal> totals = new HashMap<>();
        for (Order o : orderRepository.findByPlacedAtBetweenOrderByPlacedAtDesc(fromTs, toTs)) {
            if (o.getOrderStatus() == OrderStatus.CANCELLED || o.getOrderStatus() == OrderStatus.REJECTED) continue;
            for (OrderItem item : orderItemRepository.findByOrderIdOrderByIdAsc(o.getId())) {
                if (item.getProduct() == null) continue;
                BigDecimal kg = UnitNormalizationUtil.toKilograms(item.getQuantity(), item.getUnit(), item.getProduct());
                totals.merge(item.getProduct().getId(), kg, BigDecimal::add);
            }
        }
        Map<Long, BigDecimal> avg = new HashMap<>();
        totals.forEach((k, v) -> avg.put(k, v.divide(BigDecimal.valueOf(14), 3, RoundingMode.HALF_UP)));
        return avg;
    }

    private IntelligenceDtos.ReplenishmentItemDto toDto(ReplenishmentRecommendation r) {
        return IntelligenceDtos.ReplenishmentItemDto.builder()
                .id(r.getId())
                .recommendationCode(r.getRecommendationCode())
                .productId(r.getProduct().getId())
                .productName(r.getProduct().getName())
                .sku(r.getProduct().getSku())
                .preferredSupplierId(r.getPreferredSupplier() != null ? r.getPreferredSupplier().getId() : null)
                .supplierName(r.getPreferredSupplier() != null ? r.getPreferredSupplier().getSupplierName() : "Unassigned")
                .recommendationDate(r.getRecommendationDate())
                .currentAvailableQtyKg(r.getCurrentAvailableQtyKg())
                .reservedQtyKg(r.getReservedQtyKg())
                .incomingPoQtyKg(r.getIncomingPoQtyKg())
                .expiringSoonQtyKg(r.getExpiringSoonQtyKg())
                .forecastDailyDemandKg(r.getForecastDailyDemandKg())
                .leadTimeDays(r.getLeadTimeDays())
                .safetyStockKg(r.getSafetyStockKg())
                .reorderPointKg(r.getReorderPointKg())
                .suggestedOrderQtyKg(r.getSuggestedOrderQtyKg())
                .approvedOrderQtyKg(r.getApprovedOrderQtyKg())
                .estimatedUnitCost(r.getEstimatedUnitCost())
                .estimatedTotalCost(r.getEstimatedTotalCost())
                .urgencyLevel(r.getUrgencyLevel())
                .status(r.getStatus().name())
                .rationale(r.getRationale())
                .draftPurchaseOrderId(r.getDraftPurchaseOrderId())
                .reviewNotes(r.getReviewNotes())
                .build();
    }
}
