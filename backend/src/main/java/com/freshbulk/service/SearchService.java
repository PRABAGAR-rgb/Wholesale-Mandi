package com.freshbulk.service;

import com.freshbulk.dto.category.CategoryDto;
import com.freshbulk.dto.product.ProductFilterParams;
import com.freshbulk.dto.search.ProductSuggestionDto;
import com.freshbulk.dto.search.SearchSuggestionsDto;
import com.freshbulk.entity.Product;
import com.freshbulk.entity.ProductImage;
import com.freshbulk.mapper.ProductMapper;
import com.freshbulk.repository.ProductRepository;
import com.freshbulk.specification.ProductSpecification;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;

/**
 * Search suggestion service for header autocomplete across vegetables and categories.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SearchService {

    private final ProductRepository productRepository;
    private final ProductQueryService productQueryService;
    private final CategoryQueryService categoryQueryService;
    private final ProductMapper productMapper;

    public SearchSuggestionsDto getSuggestions(String query, int limit) {
        String trimmed = query != null ? query.trim() : "";
        if (!StringUtils.hasText(trimmed)) {
            return SearchSuggestionsDto.builder()
                    .query("")
                    .products(List.of())
                    .categories(List.of())
                    .build();
        }

        int safeLimit = Math.min(Math.max(limit, 1), 10);
        ProductFilterParams filters = ProductFilterParams.builder()
                .query(trimmed)
                .build();

        List<Product> matchingProducts = productRepository.findAll(
                ProductSpecification.publicCatalogue(filters, List.of()),
                PageRequest.of(0, safeLimit, Sort.by(Sort.Order.desc("isFeatured"), Sort.Order.asc("name")))
        ).getContent();

        List<Long> productIds = matchingProducts.stream().map(Product::getId).toList();
        Map<Long, List<ProductImage>> imagesByProduct = productQueryService.loadImagesMap(productIds);

        List<ProductSuggestionDto> productSuggestions = matchingProducts.stream()
                .map(product -> productMapper.toSuggestionDto(
                        product,
                        imagesByProduct.getOrDefault(product.getId(), List.of())
                ))
                .toList();

        List<CategoryDto> categorySuggestions = categoryQueryService.getFlatActiveCategoriesMatching(trimmed, 4);

        return SearchSuggestionsDto.builder()
                .query(trimmed)
                .products(productSuggestions)
                .categories(categorySuggestions)
                .build();
    }
}
