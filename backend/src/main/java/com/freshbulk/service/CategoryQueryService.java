package com.freshbulk.service;

import com.freshbulk.dto.category.CategoryDto;
import com.freshbulk.entity.Category;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.mapper.CategoryMapper;
import com.freshbulk.repository.CategoryRepository;
import com.freshbulk.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Read-only query service for active wholesale vegetable categories.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CategoryQueryService {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final CategoryMapper categoryMapper;

    public List<CategoryDto> getActiveCategories() {
        List<Category> allActive = categoryRepository.findByIsActiveTrueOrderByDisplayOrderAsc();
        Map<Long, Long> directCounts = loadDirectCountsByCategory();
        Map<Long, List<Category>> childrenByParent = new HashMap<>();

        for (Category category : allActive) {
            if (category.getParent() != null) {
                childrenByParent
                        .computeIfAbsent(category.getParent().getId(), ignored -> new ArrayList<>())
                        .add(category);
            }
        }

        return allActive.stream()
                .filter(cat -> cat.getParent() == null)
                .map(parent -> buildCategoryTree(parent, childrenByParent, directCounts))
                .toList();
    }

    public List<CategoryDto> getFlatActiveCategoriesMatching(String query, int limit) {
        if (!StringUtils.hasText(query)) {
            return List.of();
        }
        String needle = query.trim().toLowerCase(Locale.ROOT);
        Map<Long, Long> directCounts = loadDirectCountsByCategory();
        return categoryRepository.findByIsActiveTrueOrderByDisplayOrderAsc().stream()
                .filter(cat -> cat.getName().toLowerCase(Locale.ROOT).contains(needle)
                        || cat.getSlug().toLowerCase(Locale.ROOT).contains(needle))
                .limit(limit)
                .map(cat -> categoryMapper.toDto(cat, directCounts.getOrDefault(cat.getId(), 0L), List.of()))
                .toList();
    }

    public CategoryDto getCategoryBySlug(String slug) {
        Category category = categoryRepository.findBySlugAndIsActiveTrue(slug)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + slug));

        Map<Long, Long> directCounts = loadDirectCountsByCategory();
        List<Category> children = categoryRepository.findByParentIdAndIsActiveTrueOrderByDisplayOrderAsc(category.getId());
        List<CategoryDto> subDtos = children.stream()
                .map(child -> categoryMapper.toDto(child, directCounts.getOrDefault(child.getId(), 0L), List.of()))
                .toList();

        long totalCount = directCounts.getOrDefault(category.getId(), 0L)
                + subDtos.stream().mapToLong(CategoryDto::getProductCount).sum();

        return categoryMapper.toDto(category, totalCount, subDtos);
    }

    public List<Long> resolveCategoryAndSubtreeIds(String slug) {
        if (!StringUtils.hasText(slug)) {
            return List.of();
        }
        return categoryRepository.findBySlugAndIsActiveTrue(slug.trim())
                .map(category -> {
                    List<Long> ids = new ArrayList<>();
                    ids.add(category.getId());
                    categoryRepository.findByParentIdAndIsActiveTrueOrderByDisplayOrderAsc(category.getId())
                            .forEach(child -> ids.add(child.getId()));
                    return ids;
                })
                .orElse(List.of());
    }

    private CategoryDto buildCategoryTree(
            Category category,
            Map<Long, List<Category>> childrenByParent,
            Map<Long, Long> directCounts
    ) {
        List<Category> children = childrenByParent.getOrDefault(category.getId(), List.of());
        List<CategoryDto> childDtos = children.stream()
                .map(child -> buildCategoryTree(child, childrenByParent, directCounts))
                .toList();

        long totalCount = directCounts.getOrDefault(category.getId(), 0L)
                + childDtos.stream().mapToLong(CategoryDto::getProductCount).sum();

        return categoryMapper.toDto(category, totalCount, childDtos);
    }

    private Map<Long, Long> loadDirectCountsByCategory() {
        Map<Long, Long> counts = new HashMap<>();
        for (Object[] row : productRepository.countPublicActiveByCategory()) {
            Long categoryId = ((Number) row[0]).longValue();
            Long count = ((Number) row[1]).longValue();
            counts.put(categoryId, count);
        }
        return counts;
    }
}
