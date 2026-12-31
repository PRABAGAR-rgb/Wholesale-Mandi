package com.freshbulk.service;

import com.freshbulk.dto.phase8.TaxAndInvoiceDtos;
import com.freshbulk.entity.Order;
import com.freshbulk.entity.OrderItem;
import com.freshbulk.entity.Product;
import com.freshbulk.entity.ProductTaxRate;
import com.freshbulk.entity.TaxConfiguration;
import com.freshbulk.enums.SecurityEventStatus;
import com.freshbulk.enums.SecurityEventType;
import com.freshbulk.enums.TaxClassification;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.repository.ProductRepository;
import com.freshbulk.repository.ProductTaxRateRepository;
import com.freshbulk.repository.TaxConfigurationRepository;
import com.freshbulk.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Configurable Indian GST calculation engine supporting GST-exempt fresh produce,
 * taxable packaged/processed goods, intra-state CGST+SGST vs inter-state IGST,
 * UTGST treatment, and immutable historical snapshots on order items and invoices.
 */
@Service
@RequiredArgsConstructor
public class TaxCalculationService {

    private static final java.util.Set<String> UNION_TERRITORIES_WITHOUT_LEGISLATURE = java.util.Set.of(
            "CHANDIGARH", "LADAKH", "LAKSHADWEEP",
            "DADRA AND NAGAR HAVELI AND DAMAN AND DIU", "ANDAMAN AND NICOBAR ISLANDS"
    );

    private final TaxConfigurationRepository taxConfigurationRepository;
    private final ProductTaxRateRepository productTaxRateRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final ErpAuditService erpAuditService;
    private final SecurityAuditService securityAuditService;

    @Transactional
    public TaxConfiguration getOrInitializeConfig() {
        return taxConfigurationRepository.findTopByActiveTrueOrderByIdDesc().orElseGet(() -> {
            TaxConfiguration cfg = new TaxConfiguration();
            return taxConfigurationRepository.save(cfg);
        });
    }

    @Transactional
    public TaxAndInvoiceDtos.TaxConfigurationDto getConfigDto() {
        return toConfigDto(getOrInitializeConfig());
    }

    @Transactional
    public TaxAndInvoiceDtos.TaxConfigurationDto updateTaxConfig(
            TaxAndInvoiceDtos.TaxConfigurationUpdateRequest req,
            Long actorUserId,
            HttpServletRequest httpRequest
    ) {
        TaxConfiguration cfg = getOrInitializeConfig();
        boolean prevRegistered = cfg.isGstRegistered();
        if (Boolean.TRUE.equals(req.getGstRegistered())) {
            String effectiveGstin = StringUtils.hasText(req.getGstin()) ? req.getGstin().trim().toUpperCase() : cfg.getGstin();
            if (!StringUtils.hasText(effectiveGstin) || effectiveGstin.length() != 15) {
                throw new BadRequestException("A valid 15-character GSTIN is required before enabling GST registration.");
            }
            cfg.setGstin(effectiveGstin);
            cfg.setGstRegistered(true);
        } else if (Boolean.FALSE.equals(req.getGstRegistered())) {
            cfg.setGstRegistered(false);
        }

        if (StringUtils.hasText(req.getGstin()) && !Boolean.FALSE.equals(req.getGstRegistered())) {
            cfg.setGstin(req.getGstin().trim().toUpperCase());
        }
        if (StringUtils.hasText(req.getLegalBusinessName())) cfg.setLegalBusinessName(req.getLegalBusinessName().trim());
        if (StringUtils.hasText(req.getTradeName())) cfg.setTradeName(req.getTradeName().trim());
        if (StringUtils.hasText(req.getRegisteredAddress())) cfg.setRegisteredAddress(req.getRegisteredAddress().trim());
        if (StringUtils.hasText(req.getStateName())) cfg.setStateName(req.getStateName().trim());
        if (StringUtils.hasText(req.getStateCode())) cfg.setStateCode(req.getStateCode().trim());
        if (StringUtils.hasText(req.getDefaultPlaceOfSupply())) cfg.setDefaultPlaceOfSupply(req.getDefaultPlaceOfSupply().trim());
        if (req.getPricesTaxInclusive() != null) cfg.setPricesTaxInclusive(req.getPricesTaxInclusive());
        if (req.getDeliveryChargeTaxRate() != null) cfg.setDeliveryChargeTaxRate(req.getDeliveryChargeTaxRate().setScale(2, RoundingMode.HALF_UP));
        if (req.getDeliveryChargeSacCode() != null) cfg.setDeliveryChargeSacCode(req.getDeliveryChargeSacCode().trim());
        if (StringUtils.hasText(req.getInvoicePrefix())) cfg.setInvoicePrefix(req.getInvoicePrefix().trim().toUpperCase());
        if (StringUtils.hasText(req.getFinancialYearCode())) cfg.setFinancialYearCode(req.getFinancialYearCode().trim());
        if (req.getDefaultDocumentTerms() != null) cfg.setDefaultDocumentTerms(req.getDefaultDocumentTerms().trim());
        cfg.setUpdatedBy(actorUserId != null ? userRepository.findById(actorUserId).orElse(null) : null);

        cfg = taxConfigurationRepository.save(cfg);

        erpAuditService.record(
                actorUserId, "SUPER_ADMIN", "TAX_CONFIGURATION_CHANGED", "TAX_CONFIGURATION", cfg.getId(),
                Map.of("gstRegistered", prevRegistered),
                Map.of("gstRegistered", cfg.isGstRegistered(), "stateName", cfg.getStateName(), "fy", cfg.getFinancialYearCode()),
                "Updated GST and billing configuration", httpRequest
        );
        securityAuditService.recordEvent(
                cfg.getUpdatedBy(), SecurityEventType.TAX_CONFIGURATION_CHANGED, SecurityEventStatus.SUCCESS,
                httpRequest, "GST configuration updated (registered=" + cfg.isGstRegistered() + ")"
        );
        return toConfigDto(cfg);
    }

    @Transactional
    public TaxAndInvoiceDtos.ProductTaxRateDto configureProductTaxRate(
            TaxAndInvoiceDtos.ProductTaxRateRequest req,
            Long actorUserId,
            HttpServletRequest httpRequest
    ) {
        Product product = productRepository.findByIdWithDetails(req.getProductId())
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + req.getProductId()));
        BigDecimal effectiveGst = req.getTaxClassification() == TaxClassification.TAXABLE
                ? req.getGstRate().setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        if (req.getTaxClassification() != TaxClassification.TAXABLE && req.getGstRate().compareTo(BigDecimal.ZERO) > 0) {
            throw new BadRequestException("Non-taxable / Exempt / Nil-rated classifications must have 0.00 GST rate.");
        }

        LocalDate effectiveFrom = req.getEffectiveFrom() != null ? req.getEffectiveFrom() : LocalDate.now();
        // Deactivate superseded entries effective on or before new effectiveFrom
        for (ProductTaxRate existing : productTaxRateRepository.findByProductIdOrderByEffectiveFromDesc(product.getId())) {
            if (existing.isActive() && !existing.getEffectiveFrom().isAfter(effectiveFrom)) {
                existing.setActive(false);
                if (existing.getEffectiveTo() == null) {
                    existing.setEffectiveTo(effectiveFrom.minusDays(1));
                }
                productTaxRateRepository.save(existing);
            }
        }

        BigDecimal half = effectiveGst.divide(new BigDecimal("2"), 2, RoundingMode.HALF_UP);
        ProductTaxRate rate = new ProductTaxRate();
        rate.setProduct(product);
        rate.setHsnCode(StringUtils.hasText(req.getHsnCode()) ? req.getHsnCode().trim() : product.getHsnCode());
        rate.setTaxClassification(req.getTaxClassification());
        rate.setGstRate(effectiveGst);
        rate.setCgstRate(half);
        rate.setSgstRate(half);
        rate.setIgstRate(effectiveGst);
        rate.setUtgstRate(half);
        rate.setEffectiveFrom(effectiveFrom);
        rate.setEffectiveTo(req.getEffectiveTo());
        rate.setActive(true);
        rate.setUpdatedBy(actorUserId != null ? userRepository.findById(actorUserId).orElse(null) : null);
        rate = productTaxRateRepository.save(rate);

        // Keep product reference snapshot in sync for future storefront display without altering historical invoices
        product.setHsnCode(rate.getHsnCode());
        product.setTaxRate(effectiveGst);
        productRepository.save(product);

        erpAuditService.record(
                actorUserId, "ADMIN", "PRODUCT_TAX_RATE_UPDATED", "PRODUCT_TAX_RATE", rate.getId(),
                null, Map.of("productId", product.getId(), "classification", rate.getTaxClassification().name(), "gstRate", effectiveGst),
                "Updated product HSN/GST rate", httpRequest
        );
        return toProductRateDto(rate);
    }

    @Transactional(readOnly = true)
    public List<TaxAndInvoiceDtos.ProductTaxRateDto> listProductTaxRates(Long productId) {
        List<ProductTaxRate> list = productId != null
                ? productTaxRateRepository.findByProductIdOrderByEffectiveFromDesc(productId)
                : productTaxRateRepository.findAll();
        return list.stream().map(this::toProductRateDto).toList();
    }

    /**
     * Computes immutable tax breakdown for a line item given business registration status and place of supply.
     */
    @Transactional(readOnly = true)
    public TaxAndInvoiceDtos.LineTaxBreakdown calculateLineTax(
            Product product,
            BigDecimal lineNetAmount,
            String placeOfSupplyState,
            LocalDate supplyDate
    ) {
        TaxConfiguration cfg = getOrInitializeConfig();
        LocalDate evalDate = supplyDate != null ? supplyDate : LocalDate.now();
        ProductTaxRate activeRate = productTaxRateRepository.findEffectiveRate(product.getId(), evalDate).orElse(null);

        String hsnCode = activeRate != null && StringUtils.hasText(activeRate.getHsnCode())
                ? activeRate.getHsnCode()
                : product.getHsnCode();

        TaxClassification classification = activeRate != null
                ? activeRate.getTaxClassification()
                : (product.getTaxRate() != null && product.getTaxRate().compareTo(BigDecimal.ZERO) > 0
                ? TaxClassification.TAXABLE : TaxClassification.EXEMPT);

        BigDecimal gstRate = activeRate != null
                ? activeRate.getGstRate()
                : (product.getTaxRate() != null ? product.getTaxRate() : BigDecimal.ZERO);

        if (!cfg.isGstRegistered() || classification != TaxClassification.TAXABLE || gstRate.compareTo(BigDecimal.ZERO) <= 0) {
            BigDecimal zero = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            return TaxAndInvoiceDtos.LineTaxBreakdown.builder()
                    .productId(product.getId())
                    .hsnCode(hsnCode)
                    .classification(!cfg.isGstRegistered() ? TaxClassification.EXEMPT : classification)
                    .gstRate(zero)
                    .taxableValue(lineNetAmount.setScale(2, RoundingMode.HALF_UP))
                    .cgstAmount(zero)
                    .sgstAmount(zero)
                    .igstAmount(zero)
                    .utgstAmount(zero)
                    .totalTax(zero)
                    .lineTotal(lineNetAmount.setScale(2, RoundingMode.HALF_UP))
                    .build();
        }

        BigDecimal taxableValue;
        BigDecimal totalTax;
        if (cfg.isPricesTaxInclusive()) {
            BigDecimal divisor = BigDecimal.ONE.add(gstRate.divide(new BigDecimal("100"), 6, RoundingMode.HALF_UP));
            taxableValue = lineNetAmount.divide(divisor, 2, RoundingMode.HALF_UP);
            totalTax = lineNetAmount.subtract(taxableValue).setScale(2, RoundingMode.HALF_UP);
        } else {
            taxableValue = lineNetAmount.setScale(2, RoundingMode.HALF_UP);
            totalTax = taxableValue.multiply(gstRate).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
        }

        BigDecimal cgst = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal sgst = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal igst = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal utgst = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        String targetState = StringUtils.hasText(placeOfSupplyState) ? placeOfSupplyState.trim() : cfg.getStateName();
        boolean intraState = cfg.getStateName().equalsIgnoreCase(targetState);
        if (intraState) {
            cgst = totalTax.divide(new BigDecimal("2"), 2, RoundingMode.HALF_UP);
            BigDecimal remainder = totalTax.subtract(cgst).setScale(2, RoundingMode.HALF_UP);
            if (UNION_TERRITORIES_WITHOUT_LEGISLATURE.contains(targetState.toUpperCase())) {
                utgst = remainder;
            } else {
                sgst = remainder;
            }
        } else {
            igst = totalTax;
        }

        return TaxAndInvoiceDtos.LineTaxBreakdown.builder()
                .productId(product.getId())
                .hsnCode(hsnCode)
                .classification(classification)
                .gstRate(gstRate.setScale(2, RoundingMode.HALF_UP))
                .taxableValue(taxableValue)
                .cgstAmount(cgst)
                .sgstAmount(sgst)
                .igstAmount(igst)
                .utgstAmount(utgst)
                .totalTax(totalTax)
                .lineTotal(taxableValue.add(totalTax).setScale(2, RoundingMode.HALF_UP))
                .build();
    }

    public void applyOrderTaxBreakdown(Order order, List<OrderItem> items, BigDecimal deliveryCharge, String placeOfSupplyState) {
        TaxConfiguration cfg = getOrInitializeConfig();
        BigDecimal taxableSub = BigDecimal.ZERO;
        BigDecimal cgst = BigDecimal.ZERO;
        BigDecimal sgst = BigDecimal.ZERO;
        BigDecimal igst = BigDecimal.ZERO;
        BigDecimal utgst = BigDecimal.ZERO;

        for (OrderItem item : items) {
            BigDecimal discount = item.getDiscountAmount() != null ? item.getDiscountAmount() : BigDecimal.ZERO;
            BigDecimal grossNet = item.getUnitPrice().multiply(item.getQuantity())
                    .subtract(discount)
                    .max(BigDecimal.ZERO)
                    .setScale(2, RoundingMode.HALF_UP);
            TaxAndInvoiceDtos.LineTaxBreakdown lb = calculateLineTax(item.getProduct(), grossNet, placeOfSupplyState, LocalDate.now());
            item.setHsnCodeSnapshot(lb.getHsnCode());
            item.setTaxClassificationSnapshot(lb.getClassification());
            item.setTaxRate(lb.getGstRate());
            item.setTaxAmount(lb.getTotalTax());
            item.setCgstAmount(lb.getCgstAmount());
            item.setSgstAmount(lb.getSgstAmount());
            item.setIgstAmount(lb.getIgstAmount());
            item.setUtgstAmount(lb.getUtgstAmount());
            item.setTotalPrice(lb.getLineTotal());

            taxableSub = taxableSub.add(lb.getTaxableValue());
            cgst = cgst.add(lb.getCgstAmount());
            sgst = sgst.add(lb.getSgstAmount());
            igst = igst.add(lb.getIgstAmount());
            utgst = utgst.add(lb.getUtgstAmount());
        }

        if (cfg.isGstRegistered()
                && deliveryCharge != null
                && deliveryCharge.compareTo(BigDecimal.ZERO) > 0
                && cfg.getDeliveryChargeTaxRate() != null
                && cfg.getDeliveryChargeTaxRate().compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal delTax = deliveryCharge.multiply(cfg.getDeliveryChargeTaxRate())
                    .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
            String targetState = StringUtils.hasText(placeOfSupplyState) ? placeOfSupplyState.trim() : cfg.getStateName();
            if (cfg.getStateName().equalsIgnoreCase(targetState)) {
                BigDecimal half = delTax.divide(new BigDecimal("2"), 2, RoundingMode.HALF_UP);
                cgst = cgst.add(half);
                if (UNION_TERRITORIES_WITHOUT_LEGISLATURE.contains(targetState.toUpperCase())) {
                    utgst = utgst.add(delTax.subtract(half));
                } else {
                    sgst = sgst.add(delTax.subtract(half));
                }
            } else {
                igst = igst.add(delTax);
            }
        }

        order.setTaxableSubtotal(taxableSub.setScale(2, RoundingMode.HALF_UP));
        order.setCgstAmount(cgst.setScale(2, RoundingMode.HALF_UP));
        order.setSgstAmount(sgst.setScale(2, RoundingMode.HALF_UP));
        order.setIgstAmount(igst.setScale(2, RoundingMode.HALF_UP));
        order.setUtgstAmount(utgst.setScale(2, RoundingMode.HALF_UP));
        order.setTaxAmount(cgst.add(sgst).add(igst).add(utgst).setScale(2, RoundingMode.HALF_UP));
        order.setPlaceOfSupply(StringUtils.hasText(placeOfSupplyState) ? placeOfSupplyState.trim() : cfg.getDefaultPlaceOfSupply());
    }

    public TaxAndInvoiceDtos.TaxConfigurationDto toConfigDto(TaxConfiguration c) {
        return TaxAndInvoiceDtos.TaxConfigurationDto.builder()
                .id(c.getId())
                .gstRegistered(c.isGstRegistered())
                .legalBusinessName(c.getLegalBusinessName())
                .tradeName(c.getTradeName())
                .gstin(c.getGstin())
                .registeredAddress(c.getRegisteredAddress())
                .stateName(c.getStateName())
                .stateCode(c.getStateCode())
                .defaultPlaceOfSupply(c.getDefaultPlaceOfSupply())
                .pricesTaxInclusive(c.isPricesTaxInclusive())
                .deliveryChargeTaxRate(c.getDeliveryChargeTaxRate())
                .deliveryChargeSacCode(c.getDeliveryChargeSacCode())
                .invoicePrefix(c.getInvoicePrefix())
                .financialYearCode(c.getFinancialYearCode())
                .defaultDocumentTerms(c.getDefaultDocumentTerms())
                .updatedAt(c.getUpdatedAt())
                .build();
    }

    private TaxAndInvoiceDtos.ProductTaxRateDto toProductRateDto(ProductTaxRate r) {
        return TaxAndInvoiceDtos.ProductTaxRateDto.builder()
                .id(r.getId())
                .productId(r.getProduct().getId())
                .productName(r.getProduct().getName())
                .sku(r.getProduct().getSku())
                .hsnCode(r.getHsnCode())
                .taxClassification(r.getTaxClassification())
                .gstRate(r.getGstRate())
                .cgstRate(r.getCgstRate())
                .sgstRate(r.getSgstRate())
                .igstRate(r.getIgstRate())
                .utgstRate(r.getUtgstRate())
                .effectiveFrom(r.getEffectiveFrom())
                .effectiveTo(r.getEffectiveTo())
                .active(r.isActive())
                .build();
    }
}
