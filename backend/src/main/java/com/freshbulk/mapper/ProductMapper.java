package com.freshbulk.mapper;

import com.freshbulk.dto.product.BulkPricingTierDto;
import com.freshbulk.dto.product.ProductDetailDto;
import com.freshbulk.dto.product.ProductImageDto;
import com.freshbulk.dto.product.ProductSummaryDto;
import com.freshbulk.dto.search.ProductSuggestionDto;
import com.freshbulk.entity.BulkPricing;
import com.freshbulk.entity.Product;
import com.freshbulk.entity.ProductImage;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

@Component
public class ProductMapper {

    public static final String CATALOGUE_PRICE_SOURCE_LABEL = "FreshBulk catalogue price";

    public ProductSummaryDto toSummaryDto(
            Product product,
            BigDecimal availableStock,
            List<ProductImage> images,
            List<BulkPricing> bulkTiers
    ) {
        BigDecimal safeStock = availableStock != null ? availableStock : BigDecimal.ZERO;
        List<BulkPricing> safeTiers = bulkTiers != null ? bulkTiers : List.of();
        BigDecimal lowestTierPrice = safeTiers.stream()
                .map(BulkPricing::getPricePerUnit)
                .min(BigDecimal::compareTo)
                .orElse(null);

        return ProductSummaryDto.builder()
                .id(product.getId())
                .name(product.getName())
                .slug(product.getSlug())
                .sku(product.getSku())
                .shortDescription(product.getShortDescription())
                .categoryId(product.getCategory().getId())
                .categoryName(product.getCategory().getName())
                .categorySlug(product.getCategory().getSlug())
                .supplierId(product.getSupplier().getId())
                .supplierName(product.getSupplier().getSupplierName())
                .baseUnit(product.getBaseUnit())
                .basePrice(product.getBasePrice())
                .taxRate(product.getTaxRate())
                .hsnCode(product.getHsnCode())
                .minimumOrderQuantity(product.getMinimumOrderQuantity())
                .quantityIncrement(product.getQuantityIncrement())
                .qualityGrade(product.getQualityGrade())
                .originLocation(product.getOriginLocation())
                .organic(product.isOrganic())
                .featured(product.isFeatured())
                .availableStock(safeStock)
                .inStock(safeStock.compareTo(BigDecimal.ZERO) > 0)
                .primaryImageUrl(resolvePrimaryImageUrl(images))
                .bulkPricingAvailable(!safeTiers.isEmpty())
                .lowestBulkPrice(lowestTierPrice)
                .updatedAt(product.getUpdatedAt())
                .build();
    }

    public ProductDetailDto toDetailDto(
            Product product,
            BigDecimal availableStock,
            List<ProductImage> images,
            List<BulkPricing> bulkTiers
    ) {
        BigDecimal safeStock = availableStock != null ? availableStock : BigDecimal.ZERO;

        return ProductDetailDto.builder()
                .id(product.getId())
                .name(product.getName())
                .slug(product.getSlug())
                .sku(product.getSku())
                .shortDescription(product.getShortDescription())
                .description(product.getDescription())
                .categoryId(product.getCategory().getId())
                .categoryName(product.getCategory().getName())
                .categorySlug(product.getCategory().getSlug())
                .supplierId(product.getSupplier().getId())
                .supplierName(product.getSupplier().getSupplierName())
                .farmName(product.getSupplier().getFarmName())
                .baseUnit(product.getBaseUnit())
                .basePrice(product.getBasePrice())
                .taxRate(product.getTaxRate())
                .hsnCode(product.getHsnCode())
                .minimumOrderQuantity(product.getMinimumOrderQuantity())
                .quantityIncrement(product.getQuantityIncrement())
                .qualityGrade(product.getQualityGrade())
                .originLocation(product.getOriginLocation())
                .organic(product.isOrganic())
                .featured(product.isFeatured())
                .availableStock(safeStock)
                .inStock(safeStock.compareTo(BigDecimal.ZERO) > 0)
                .images(images == null ? List.of() : images.stream().map(this::toImageDto).toList())
                .bulkPricingTiers(bulkTiers == null ? List.of() : bulkTiers.stream().map(this::toBulkPricingTierDto).toList())
                .priceSourceLabel(CATALOGUE_PRICE_SOURCE_LABEL)
                .updatedAt(product.getUpdatedAt())
                .build();
    }

    public ProductImageDto toImageDto(ProductImage image) {
        return ProductImageDto.builder()
                .id(image.getId())
                .imageUrl(image.getImageUrl())
                .altText(image.getAltText())
                .displayOrder(image.getDisplayOrder())
                .primary(image.isPrimary())
                .build();
    }

    public BulkPricingTierDto toBulkPricingTierDto(BulkPricing tier) {
        return BulkPricingTierDto.builder()
                .id(tier.getId())
                .minimumQuantity(tier.getMinimumQuantity())
                .maximumQuantity(tier.getMaximumQuantity())
                .pricePerUnit(tier.getPricePerUnit())
                .effectiveFrom(tier.getEffectiveFrom())
                .effectiveUntil(tier.getEffectiveUntil())
                .active(tier.isActive())
                .build();
    }

    public ProductSuggestionDto toSuggestionDto(Product product, List<ProductImage> images) {
        return ProductSuggestionDto.builder()
                .id(product.getId())
                .name(product.getName())
                .slug(product.getSlug())
                .sku(product.getSku())
                .categoryName(product.getCategory().getName())
                .baseUnit(product.getBaseUnit())
                .basePrice(product.getBasePrice())
                .primaryImageUrl(resolvePrimaryImageUrl(images))
                .build();
    }

    public String resolvePrimaryImageUrl(List<ProductImage> images) {
        if (images == null || images.isEmpty()) {
            return null;
        }
        return images.stream()
                .filter(ProductImage::isPrimary)
                .findFirst()
                .orElse(images.get(0))
                .getImageUrl();
    }
}
