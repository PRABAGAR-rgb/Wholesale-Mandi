package com.freshbulk.service;

import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.erp.PurchaseDtos;
import com.freshbulk.entity.GoodsReceipt;
import com.freshbulk.entity.GoodsReceiptItem;
import com.freshbulk.entity.InventoryBatch;
import com.freshbulk.entity.InventoryMovement;
import com.freshbulk.entity.Product;
import com.freshbulk.entity.PurchaseOrder;
import com.freshbulk.entity.PurchaseOrderItem;
import com.freshbulk.entity.User;
import com.freshbulk.enums.BatchStatus;
import com.freshbulk.enums.EmailType;
import com.freshbulk.enums.FreshnessLevel;
import com.freshbulk.enums.InventoryMovementType;
import com.freshbulk.enums.NotificationType;
import com.freshbulk.enums.ProductStatus;
import com.freshbulk.enums.PurchaseStatus;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.DuplicateResourceException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.repository.GoodsReceiptItemRepository;
import com.freshbulk.repository.GoodsReceiptRepository;
import com.freshbulk.repository.InventoryBatchRepository;
import com.freshbulk.repository.InventoryMovementRepository;
import com.freshbulk.repository.ProductRepository;
import com.freshbulk.repository.PurchaseOrderItemRepository;
import com.freshbulk.repository.PurchaseOrderRepository;
import com.freshbulk.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Transactional Goods Receipt Note (GRN) service.
 * Only accepted vegetables enter sellable inventory batches and recognize supplier payable ledger entries.
 * Rejected and damaged quantities are tracked without entering sellable inventory.
 */
@Service
@RequiredArgsConstructor
public class GoodsReceiptService {

    private static final DateTimeFormatter BATCH_DATE_FMT = DateTimeFormatter.BASIC_ISO_DATE;

    private final GoodsReceiptRepository grnRepository;
    private final GoodsReceiptItemRepository grnItemRepository;
    private final PurchaseOrderRepository poRepository;
    private final PurchaseOrderItemRepository poItemRepository;
    private final InventoryBatchRepository batchRepository;
    private final InventoryMovementRepository movementRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final PurchaseService purchaseService;
    private final SupplierLedgerService supplierLedgerService;
    private final InventoryCostService inventoryCostService;
    private final InventoryManagementService inventoryManagementService;
    private final ErpNumberService numberService;
    private final BusinessSettingsService settingsService;
    private final ErpAuditService erpAuditService;
    private final NotificationService notificationService;
    private final EmailNotificationService emailNotificationService;

    @Transactional
    public PurchaseDtos.GoodsReceiptDto recordGoodsReceipt(
            PurchaseDtos.CreateGrnRequest req,
            Long actorUserId,
            HttpServletRequest httpRequest
    ) {
        if (StringUtils.hasText(req.getIdempotencyKey())) {
            GoodsReceipt existing = grnRepository.findByIdempotencyKey(req.getIdempotencyKey().trim()).orElse(null);
            if (existing != null) {
                throw new DuplicateResourceException("Goods receipt already processed with idempotency key " + req.getIdempotencyKey());
            }
        }

        PurchaseOrder po = poRepository.findByIdForUpdate(req.getPurchaseOrderId())
                .orElseThrow(() -> new ResourceNotFoundException("Purchase order not found: " + req.getPurchaseOrderId()));

        if (po.getPurchaseStatus() != PurchaseStatus.APPROVED
                && po.getPurchaseStatus() != PurchaseStatus.SENT_TO_SUPPLIER
                && po.getPurchaseStatus() != PurchaseStatus.PARTIALLY_RECEIVED) {
            throw new BadRequestException("Purchase order " + po.getPoNumber() + " in status " + po.getPurchaseStatus() + " cannot receive goods");
        }

        User receiver = userRepository.findById(actorUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated receiver not found"));

        LocalDate receivedDate = req.getReceivedDate() != null
                ? req.getReceivedDate()
                : LocalDate.now(settingsService.getConfiguredZone());

        List<PurchaseOrderItem> poItems = poItemRepository.findByPurchaseOrderIdOrderByIdAsc(po.getId());
        Map<Long, PurchaseOrderItem> poItemMap = new HashMap<>();
        for (PurchaseOrderItem poi : poItems) {
            poItemMap.put(poi.getId(), poi);
        }

        BigDecimal totalReceived = BigDecimal.ZERO;
        BigDecimal totalAccepted = BigDecimal.ZERO;
        BigDecimal totalRejected = BigDecimal.ZERO;
        BigDecimal totalDamaged = BigDecimal.ZERO;
        BigDecimal acceptedBaseValue = BigDecimal.ZERO;

        // First validate all line quantities before mutating stock
        Map<Long, BigDecimal> batchTotalsByItem = new HashMap<>();
        for (PurchaseDtos.GrnItemInput input : req.getItems()) {
            PurchaseOrderItem poi = poItemMap.get(input.getPurchaseOrderItemId());
            if (poi == null) {
                throw new BadRequestException("Purchase order item " + input.getPurchaseOrderItemId() + " does not belong to PO " + po.getPoNumber());
            }
            BigDecimal rec = input.getReceivedQuantity().setScale(3, RoundingMode.HALF_UP);
            BigDecimal acc = input.getAcceptedQuantity().setScale(3, RoundingMode.HALF_UP);
            BigDecimal rej = nonNegQty(input.getRejectedQuantity());
            BigDecimal dmg = nonNegQty(input.getDamagedQuantity());
            if (acc.add(rej).add(dmg).compareTo(rec) != 0) {
                throw new BadRequestException("Accepted + rejected + damaged quantity must equal received quantity for " + poi.getProductNameSnapshot());
            }
            BigDecimal runningItemRec = batchTotalsByItem.getOrDefault(poi.getId(), BigDecimal.ZERO).add(rec);
            if (runningItemRec.compareTo(poi.getRemainingReceivableQuantity()) > 0) {
                throw new BadRequestException(
                        "Received quantity (" + runningItemRec + ") exceeds remaining receivable quantity ("
                                + poi.getRemainingReceivableQuantity() + ") for " + poi.getProductNameSnapshot());
            }
            batchTotalsByItem.put(poi.getId(), runningItemRec);
            if (input.getExpiryDate() != null && input.getExpiryDate().isBefore(receivedDate)) {
                throw new BadRequestException("Expiry date cannot be earlier than received date for " + poi.getProductNameSnapshot());
            }
            totalReceived = totalReceived.add(rec);
            totalAccepted = totalAccepted.add(acc);
            totalRejected = totalRejected.add(rej);
            totalDamaged = totalDamaged.add(dmg);
            acceptedBaseValue = acceptedBaseValue.add(acc.multiply(poi.getUnitPurchasePrice()).setScale(2, RoundingMode.HALF_UP));
        }

        // Proportional procurement charge allocation without exceeding remaining unallocated PO charges
        BigDecimal totalPoCharges = po.getTotalProcurementCharges();
        BigDecimal poChargesRemaining = computeRemainingProcurementCharges(po);
        BigDecimal poSubtotal = po.getSubtotal().compareTo(BigDecimal.ZERO) > 0 ? po.getSubtotal() : BigDecimal.ONE;
        BigDecimal grnAllocatedCharges = BigDecimal.ZERO;
        if (poChargesRemaining.compareTo(BigDecimal.ZERO) > 0 && acceptedBaseValue.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal ratio = acceptedBaseValue.divide(poSubtotal, 6, RoundingMode.HALF_UP).min(BigDecimal.ONE);
            grnAllocatedCharges = totalPoCharges.multiply(ratio).setScale(2, RoundingMode.HALF_UP).min(poChargesRemaining);
        }

        GoodsReceipt grn = new GoodsReceipt();
        grn.setGrnNumber(numberService.nextNumber("GRN"));
        grn.setPurchaseOrder(po);
        grn.setSupplier(po.getSupplier());
        grn.setIdempotencyKey(StringUtils.hasText(req.getIdempotencyKey()) ? req.getIdempotencyKey().trim() : null);
        grn.setReceivedDate(receivedDate);
        grn.setTotalReceivedQuantity(totalReceived.setScale(3, RoundingMode.HALF_UP));
        grn.setTotalAcceptedQuantity(totalAccepted.setScale(3, RoundingMode.HALF_UP));
        grn.setTotalRejectedQuantity(totalRejected.setScale(3, RoundingMode.HALF_UP));
        grn.setTotalDamagedQuantity(totalDamaged.setScale(3, RoundingMode.HALF_UP));
        grn.setAllocatedProcurementCost(grnAllocatedCharges);
        grn.setAcceptedGoodsValue(acceptedBaseValue.setScale(2, RoundingMode.HALF_UP));
        grn.setTotalLandedCost(acceptedBaseValue.add(grnAllocatedCharges).setScale(2, RoundingMode.HALF_UP));
        grn.setInspectionNotes(StringUtils.hasText(req.getInspectionNotes()) ? req.getInspectionNotes().trim() : null);
        grn.setReceivedBy(receiver);
        grn = grnRepository.save(grn);

        BigDecimal remainingChargesToAssign = grnAllocatedCharges;
        List<GoodsReceiptItem> grnItems = new ArrayList<>();
        int idx = 0;
        for (PurchaseDtos.GrnItemInput input : req.getItems()) {
            idx++;
            PurchaseOrderItem poi = poItemMap.get(input.getPurchaseOrderItemId());
            Product product = poi.getProduct();

            BigDecimal rec = input.getReceivedQuantity().setScale(3, RoundingMode.HALF_UP);
            BigDecimal acc = input.getAcceptedQuantity().setScale(3, RoundingMode.HALF_UP);
            BigDecimal rej = nonNegQty(input.getRejectedQuantity());
            BigDecimal dmg = nonNegQty(input.getDamagedQuantity());

            BigDecimal itemBaseVal = acc.multiply(poi.getUnitPurchasePrice()).setScale(2, RoundingMode.HALF_UP);
            BigDecimal itemAllocatedCost = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            if (acc.compareTo(BigDecimal.ZERO) > 0 && acceptedBaseValue.compareTo(BigDecimal.ZERO) > 0) {
                if (idx == req.getItems().size()) {
                    itemAllocatedCost = remainingChargesToAssign;
                } else {
                    itemAllocatedCost = grnAllocatedCharges.multiply(itemBaseVal)
                            .divide(acceptedBaseValue, 2, RoundingMode.HALF_UP)
                            .min(remainingChargesToAssign);
                }
                remainingChargesToAssign = remainingChargesToAssign.subtract(itemAllocatedCost);
            }

            BigDecimal lineTotalCost = itemBaseVal.add(itemAllocatedCost).setScale(2, RoundingMode.HALF_UP);
            BigDecimal landedUnitCost = acc.compareTo(BigDecimal.ZERO) > 0
                    ? lineTotalCost.divide(acc, 2, RoundingMode.HALF_UP)
                    : poi.getUnitPurchasePrice();

            InventoryBatch savedBatch = null;
            String batchNo = null;
            if (acc.compareTo(BigDecimal.ZERO) > 0) {
                batchNo = StringUtils.hasText(input.getBatchNumber())
                        ? input.getBatchNumber().trim().toUpperCase()
                        : "GRN-" + product.getId() + "-" + BATCH_DATE_FMT.format(receivedDate) + "-" + UUID.randomUUID().toString().substring(0, 5).toUpperCase();
                if (batchRepository.findByProductIdAndBatchNumber(product.getId(), batchNo).isPresent()) {
                    throw new DuplicateResourceException("Batch number already exists for this product: " + batchNo);
                }

                BigDecimal stockBefore = inventoryManagementService.calculateCurrentSellable(product.getId());
                InventoryBatch batch = new InventoryBatch();
                batch.setProduct(product);
                batch.setSupplier(po.getSupplier());
                batch.setBatchNumber(batchNo);
                batch.setUnitOfMeasure(poi.getPurchasingUnit());
                batch.setReceivedQuantity(acc);
                batch.setAvailableQuantity(acc);
                batch.setReservedQuantity(new BigDecimal("0.000"));
                batch.setDamagedQuantity(dmg);
                batch.setPurchasePrice(poi.getUnitPurchasePrice());
                batch.setPurchaseOrderId(po.getId());
                batch.setGoodsReceiptId(grn.getId());
                batch.setAllocatedProcurementCost(itemAllocatedCost);
                batch.setLandedUnitCost(landedUnitCost);
                batch.setHarvestDate(input.getHarvestDate());
                batch.setReceivedDate(receivedDate);
                batch.setExpiryDate(input.getExpiryDate());
                batch.setQualityGrade(input.getQualityGrade() != null ? input.getQualityGrade() : poi.getQualityGrade());
                batch.setFreshnessLevel(FreshnessLevel.FRESH);
                batch.setInspectionNotes(StringUtils.hasText(input.getInspectionNotes()) ? input.getInspectionNotes().trim() : grn.getInspectionNotes());
                batch.setBatchStatus(BatchStatus.AVAILABLE);
                savedBatch = batchRepository.save(batch);

                BigDecimal stockAfter = stockBefore.add(acc).setScale(3, RoundingMode.HALF_UP);
                InventoryMovement mv = new InventoryMovement();
                mv.setProduct(product);
                mv.setInventoryBatch(savedBatch);
                mv.setMovementType(InventoryMovementType.STOCK_IN);
                mv.setQuantity(acc);
                mv.setStockBefore(stockBefore);
                mv.setStockAfter(stockAfter);
                mv.setReferenceType("GOODS_RECEIPT");
                mv.setReferenceId(grn.getId());
                mv.setReason("GRN " + grn.getGrnNumber() + " accepted stock-in");
                mv.setRemarks(batch.getInspectionNotes());
                mv.setPerformedBy(receiver);
                movementRepository.save(mv);

                inventoryCostService.recordBatchReceiptCost(savedBatch, acc, landedUnitCost);

                if (product.getProductStatus() == ProductStatus.OUT_OF_STOCK && stockAfter.compareTo(BigDecimal.ZERO) > 0) {
                    product.setProductStatus(ProductStatus.ACTIVE);
                    productRepository.save(product);
                }
            }

            // Update PO item cumulative quantities
            poi.setReceivedQuantity(poi.getReceivedQuantity().add(rec).setScale(3, RoundingMode.HALF_UP));
            poi.setAcceptedQuantity(poi.getAcceptedQuantity().add(acc).setScale(3, RoundingMode.HALF_UP));
            poi.setRejectedQuantity(poi.getRejectedQuantity().add(rej).setScale(3, RoundingMode.HALF_UP));
            poi.setDamagedQuantity(poi.getDamagedQuantity().add(dmg).setScale(3, RoundingMode.HALF_UP));
            poItemRepository.save(poi);

            GoodsReceiptItem grni = new GoodsReceiptItem();
            grni.setGoodsReceipt(grn);
            grni.setPurchaseOrderItem(poi);
            grni.setProduct(product);
            grni.setInventoryBatch(savedBatch);
            grni.setReceivedQuantity(rec);
            grni.setAcceptedQuantity(acc);
            grni.setRejectedQuantity(rej);
            grni.setDamagedQuantity(dmg);
            grni.setActualWeight(input.getActualWeight() != null ? input.getActualWeight().setScale(3, RoundingMode.HALF_UP) : acc);
            grni.setQualityGrade(input.getQualityGrade() != null ? input.getQualityGrade() : poi.getQualityGrade());
            grni.setBatchNumber(batchNo);
            grni.setHarvestDate(input.getHarvestDate());
            grni.setExpiryDate(input.getExpiryDate());
            grni.setUnitPurchasePrice(poi.getUnitPurchasePrice());
            grni.setAllocatedCost(itemAllocatedCost);
            grni.setLandedUnitCost(landedUnitCost);
            grni.setLineTotalCost(lineTotalCost);
            grni.setInspectionNotes(StringUtils.hasText(input.getInspectionNotes()) ? input.getInspectionNotes().trim() : null);
            grnItems.add(grnItemRepository.save(grni));
        }

        // Update PO receipt status
        PurchaseStatus prevPoStatus = po.getPurchaseStatus();
        boolean allFullyReceived = poItemRepository.findByPurchaseOrderIdOrderByIdAsc(po.getId())
                .stream()
                .allMatch(i -> i.getRemainingReceivableQuantity().compareTo(BigDecimal.ZERO) <= 0);
        PurchaseStatus nextPoStatus = allFullyReceived ? PurchaseStatus.RECEIVED : PurchaseStatus.PARTIALLY_RECEIVED;
        po.setPurchaseStatus(nextPoStatus);
        poRepository.save(po);

        purchaseService.recordHistory(po, prevPoStatus, nextPoStatus, "GRN_RECORDED", receiver,
                "Recorded " + grn.getGrnNumber() + " (Accepted: " + totalAccepted + ", Rejected: " + totalRejected + ")");

        // Recognize supplier payable only for accepted goods value
        supplierLedgerService.postAcceptedGoodsPayable(grn, receiver);

        erpAuditService.record(
                actorUserId,
                "ADMIN",
                "GOODS_RECEIVED",
                "GOODS_RECEIPT",
                grn.getId(),
                Map.of("poStatus", prevPoStatus.name()),
                Map.of("grnNumber", grn.getGrnNumber(), "poStatus", nextPoStatus.name(), "acceptedQty", totalAccepted, "rejectedQty", totalRejected, "payable", acceptedBaseValue),
                grn.getInspectionNotes(),
                httpRequest
        );

        notificationService.notifyUser(
                po.getSupplier().getUser(),
                "Goods Receipt Recorded: " + grn.getGrnNumber(),
                "GRN " + grn.getGrnNumber() + " for PO " + po.getPoNumber() + ": accepted " + totalAccepted + ", rejected " + totalRejected + ".",
                NotificationType.PURCHASE_UPDATE,
                "GOODS_RECEIPT",
                grn.getId()
        );

        emailNotificationService.queueErpNotification(
                po.getSupplier().getUser(),
                allFullyReceived ? EmailType.GOODS_RECEIVED : EmailType.GOODS_PARTIALLY_RECEIVED,
                "GRN_" + grn.getId(),
                "Arun Wholesale Mandi - Goods Receipt " + grn.getGrnNumber(),
                "Goods receipt " + grn.getGrnNumber() + " has been recorded against PO " + po.getPoNumber() + ".",
                grn.getGrnNumber(),
                nextPoStatus.name(),
                "Accepted Quantity: " + totalAccepted + " | Rejected: " + totalRejected + " | Accepted Value: INR " + acceptedBaseValue,
                "/supplier/goods-receipts"
        );

        return toDto(grn, grnItems);
    }

    @Transactional(readOnly = true)
    public PurchaseDtos.GoodsReceiptDto getGoodsReceipt(Long grnId, Long requiredSupplierId) {
        GoodsReceipt grn = grnRepository.findByIdWithDetails(grnId)
                .orElseThrow(() -> new ResourceNotFoundException("Goods receipt not found: " + grnId));
        if (requiredSupplierId != null && !grn.getSupplier().getId().equals(requiredSupplierId)) {
            throw new ResourceNotFoundException("Goods receipt not found");
        }
        return toDto(grn, grnItemRepository.findByGoodsReceiptIdOrderByIdAsc(grnId));
    }

    @Transactional(readOnly = true)
    public PagedResponse<PurchaseDtos.GoodsReceiptDto> searchGoodsReceipts(
            Long supplierId,
            Long purchaseOrderId,
            LocalDate fromDate,
            LocalDate toDate,
            String search,
            int page,
            int size
    ) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50));
        Page<GoodsReceipt> grnPage = grnRepository.searchGoodsReceipts(
                supplierId, purchaseOrderId, fromDate, toDate, StringUtils.hasText(search) ? search.trim() : null, pageable);
        List<PurchaseDtos.GoodsReceiptDto> dtos = grnPage.getContent().stream()
                .map(g -> toDto(g, grnItemRepository.findByGoodsReceiptIdOrderByIdAsc(g.getId())))
                .toList();
        return PagedResponse.fromPage(new PageImpl<>(dtos, pageable, grnPage.getTotalElements()));
    }

    private BigDecimal computeRemainingProcurementCharges(PurchaseOrder po) {
        BigDecimal totalCharges = po.getTotalProcurementCharges();
        if (totalCharges.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal alreadyAllocated = grnRepository.findByPurchaseOrderIdOrderByCreatedAtDesc(po.getId())
                .stream()
                .map(GoodsReceipt::getAllocatedProcurementCost)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return totalCharges.subtract(alreadyAllocated).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal nonNegQty(BigDecimal v) {
        return v != null ? v.max(BigDecimal.ZERO).setScale(3, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(3, RoundingMode.HALF_UP);
    }

    private PurchaseDtos.GoodsReceiptDto toDto(GoodsReceipt g, List<GoodsReceiptItem> items) {
        return PurchaseDtos.GoodsReceiptDto.builder()
                .id(g.getId())
                .grnNumber(g.getGrnNumber())
                .purchaseOrderId(g.getPurchaseOrder().getId())
                .poNumber(g.getPurchaseOrder().getPoNumber())
                .supplierId(g.getSupplier().getId())
                .supplierName(g.getSupplier().getSupplierName())
                .receivedDate(g.getReceivedDate())
                .totalReceivedQuantity(g.getTotalReceivedQuantity())
                .totalAcceptedQuantity(g.getTotalAcceptedQuantity())
                .totalRejectedQuantity(g.getTotalRejectedQuantity())
                .totalDamagedQuantity(g.getTotalDamagedQuantity())
                .allocatedProcurementCost(g.getAllocatedProcurementCost())
                .acceptedGoodsValue(g.getAcceptedGoodsValue())
                .totalLandedCost(g.getTotalLandedCost())
                .inspectionNotes(g.getInspectionNotes())
                .receivedByName(g.getReceivedBy() != null ? g.getReceivedBy().getFullName() : null)
                .createdAt(g.getCreatedAt())
                .items(items.stream().map(i -> PurchaseDtos.GoodsReceiptItemDto.builder()
                        .id(i.getId())
                        .purchaseOrderItemId(i.getPurchaseOrderItem().getId())
                        .productId(i.getProduct().getId())
                        .productName(i.getProduct().getName())
                        .inventoryBatchId(i.getInventoryBatch() != null ? i.getInventoryBatch().getId() : null)
                        .batchNumber(i.getBatchNumber())
                        .receivedQuantity(i.getReceivedQuantity())
                        .acceptedQuantity(i.getAcceptedQuantity())
                        .rejectedQuantity(i.getRejectedQuantity())
                        .damagedQuantity(i.getDamagedQuantity())
                        .actualWeight(i.getActualWeight())
                        .qualityGrade(i.getQualityGrade())
                        .harvestDate(i.getHarvestDate())
                        .expiryDate(i.getExpiryDate())
                        .unitPurchasePrice(i.getUnitPurchasePrice())
                        .allocatedCost(i.getAllocatedCost())
                        .landedUnitCost(i.getLandedUnitCost())
                        .lineTotalCost(i.getLineTotalCost())
                        .inspectionNotes(i.getInspectionNotes())
                        .build()).toList())
                .build();
    }
}
