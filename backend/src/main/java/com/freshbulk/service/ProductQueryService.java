package com.freshbulk.service;

import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.product.BulkPricingTierDto;
import com.freshbulk.dto.product.ProductDetailDto;
import com.freshbulk.dto.product.ProductFilterParams;
import com.freshbulk.dto.product.ProductSummaryDto;
import com.freshbulk.entity.BulkPricing;
import com.freshbulk.entity.Product;
import com.freshbulk.entity.ProductImage;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.mapper.ProductMapper;
import com.freshbulk.repository.BulkPricingRepository;
import com.freshbulk.repository.InventoryBatchRepository;
import com.freshbulk.repository.ProductImageRepository;
import com.freshbulk.repository.ProductRepository;
import com.freshbulk.specification.ProductSpecification;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Read-only query service for publicly visible wholesale vegetable products.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductQueryService {

    private static final int MAX_PAGE_SIZE = 50;

    private static final Map<String, Sort> SORT_WHITELIST = Map.of(
            "relevance", Sort.by(Sort.Order.desc("isFeatured"), Sort.Order.asc("name"), Sort.Order.asc("id")),
            "price,asc", Sort.by(Sort.Order.asc("basePrice"), Sort.Order.asc("id")),
            "price,desc", Sort.by(Sort.Order.desc("basePrice"), Sort.Order.asc("id")),
            "name,asc", Sort.by(Sort.Order.asc("name"), Sort.Order.asc("id")),
            "name,desc", Sort.by(Sort.Order.desc("name"), Sort.Order.asc("id")),
            "newest", Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")),
            "createdat,desc", Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))
    );

    private final ProductRepository productRepository;
    private final ProductImageRepository productImageRepository;
    private final InventoryBatchRepository inventoryBatchRepository;
    private final BulkPricingRepository bulkPricingRepository;
    private final CategoryQueryService categoryQueryService;
    private final ProductMapper productMapper;

    public PagedResponse<ProductSummaryDto> getProducts(
            ProductFilterParams filters,
            int page,
            int size,
            String sortParam
    ) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Sort sort = resolveSort(sortParam);
        Pageable pageable = PageRequest.of(safePage, safeSize, sort);

        List<Long> resolvedCategoryIds = filters != null
                ? categoryQueryService.resolveCategoryAndSubtreeIds(filters.getCategorySlug())
                : List.of();

        Page<Product> productPage = productRepository.findAll(
                ProductSpecification.publicCatalogue(filters, resolvedCategoryIds),
                pageable
        );

        List<ProductSummaryDto> summaries = enrichProducts(productPage.getContent());
        return PagedResponse.fromPage(new PageImpl<>(summaries, pageable, productPage.getTotalElements()));
    }

    public ProductDetailDto getProductBySlug(String slug) {
        Product product = findPublicActiveProductOrThrow(slug);
        return buildDetailDto(product);
    }

    public ProductDetailDto getProductByIdOrSlug(String idOrSlug) {
        Product product;
        if (idOrSlug != null && idOrSlug.matches("^\\d+$")) {
            Long id = Long.valueOf(idOrSlug);
            product = productRepository.findPublicActiveById(id)
                    .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + idOrSlug));
        } else {
            product = findPublicActiveProductOrThrow(idOrSlug);
        }
        return buildDetailDto(product);
    }

    private ProductDetailDto buildDetailDto(Product product) {
        BigDecimal stock = inventoryBatchRepository.calculateSellableStock(
                product.getId(),
                LocalDate.now(ZoneOffset.UTC)
        );
        List<ProductImage> images = productImageRepository.findByProductIdOrderByDisplayOrderAsc(product.getId());
        List<BulkPricing> tiers = bulkPricingRepository.findCurrentActiveTiers(product.getId(), Instant.now());
        return productMapper.toDetailDto(product, stock, images, tiers);
    }

    public List<ProductSummaryDto> getFeaturedProducts(int limit) {
        int safeLimit = Math.min(Math.max(limit, 1), 24);
        List<Product> products = productRepository.findPublicFeatured(PageRequest.of(0, safeLimit));
        return enrichProducts(products);
    }

    public List<ProductSummaryDto> getRelatedProducts(String slug, int limit) {
        Product current = findPublicActiveProductOrThrow(slug);
        int safeLimit = Math.min(Math.max(limit, 1), 12);
        List<Product> related = productRepository.findPublicRelated(
                current.getCategory().getId(),
                current.getId(),
                PageRequest.of(0, safeLimit)
        );
        return enrichProducts(related);
    }

    public List<BulkPricingTierDto> getBulkPricingForProduct(String slug) {
        Product product = findPublicActiveProductOrThrow(slug);
        return bulkPricingRepository.findCurrentActiveTiers(product.getId(), Instant.now())
                .stream()
                .map(productMapper::toBulkPricingTierDto)
                .toList();
    }

    public Product findPublicActiveProductOrThrow(String slug) {
        return productRepository.findPublicActiveBySlug(slug)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + slug));
    }

    public List<ProductSummaryDto> enrichProducts(List<Product> products) {
        if (products == null || products.isEmpty()) {
            return List.of();
        }
        List<Long> productIds = products.stream().map(Product::getId).toList();
        Map<Long, BigDecimal> stockByProduct = loadStockMap(productIds);
        Map<Long, List<ProductImage>> imagesByProduct = loadImagesMap(productIds);
        Map<Long, List<BulkPricing>> tiersByProduct = loadBulkTiersMap(productIds);

        return products.stream()
                .map(product -> productMapper.toSummaryDto(
                        product,
                        stockByProduct.getOrDefault(product.getId(), BigDecimal.ZERO),
                        imagesByProduct.getOrDefault(product.getId(), List.of()),
                        tiersByProduct.getOrDefault(product.getId(), List.of())
                ))
                .toList();
    }

    public Map<Long, BigDecimal> loadStockMap(List<Long> productIds) {
        Map<Long, BigDecimal> map = new HashMap<>();
        if (productIds == null || productIds.isEmpty()) {
            return map;
        }
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        for (Object[] row : inventoryBatchRepository.calculateSellableStockForProducts(productIds, today)) {
            Long productId = ((Number) row[0]).longValue();
            BigDecimal sum = (BigDecimal) row[1];
            map.put(productId, sum != null ? sum : BigDecimal.ZERO);
        }
        return map;
    }

    public Map<Long, List<ProductImage>> loadImagesMap(List<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Map.of();
        }
        return productImageRepository.findByProductIdInOrderByDisplayOrderAsc(productIds)
                .stream()
                .collect(Collectors.groupingBy(img -> img.getProduct().getId()));
    }

    public Map<Long, List<BulkPricing>> loadBulkTiersMap(List<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Map.of();
        }
        return bulkPricingRepository.findCurrentActiveTiersForProducts(productIds, Instant.now())
                .stream()
                .collect(Collectors.groupingBy(tier -> tier.getProduct().getId()));
    }

    public Sort resolveSort(String sortParam) {
        if (!StringUtils.hasText(sortParam)) {
            return SORT_WHITELIST.get("relevance");
        }
        String normalized = sortParam.trim().toLowerCase(Locale.ROOT);
        Sort sort = SORT_WHITELIST.get(normalized);
        if (sort == null) {
            throw new BadRequestException("Unsupported sort parameter: " + sortParam);
        }
        return sort;
    }
}
