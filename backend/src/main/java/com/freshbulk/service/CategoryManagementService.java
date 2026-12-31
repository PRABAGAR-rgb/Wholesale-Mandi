package com.freshbulk.service;

import com.freshbulk.dto.category.CategoryManagementDto;
import com.freshbulk.dto.category.CategorySaveRequest;
import com.freshbulk.entity.Category;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.DuplicateResourceException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.repository.CategoryRepository;
import com.freshbulk.repository.ProductRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Administrative lifecycle service for wholesale vegetable categories.
 */
@Service
@RequiredArgsConstructor
public class CategoryManagementService {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final CatalogAuditService catalogAuditService;

    @Transactional(readOnly = true)
    public List<CategoryManagementDto> listAllCategories() {
        List<Category> categories = categoryRepository.findAllByOrderByDisplayOrderAscNameAsc();
        Map<Long, Long> totalCounts = toCountMap(productRepository.countAllByCategory());
        Map<Long, Long> activeCounts = toCountMap(productRepository.countPublicActiveByCategory());
        return categories.stream()
                .map(cat -> toDto(cat, totalCounts.getOrDefault(cat.getId(), 0L),
                        activeCounts.getOrDefault(cat.getId(), 0L)))
                .toList();
    }

    @Transactional
    public CategoryManagementDto createCategory(
            CategorySaveRequest req,
            Long actorUserId,
            HttpServletRequest httpRequest
    ) {
        String slug = resolveUniqueSlug(StringUtils.hasText(req.getSlug()) ? req.getSlug() : req.getName(), null);
        Category category = new Category();
        applyFields(category, req, slug);
        Category saved = categoryRepository.save(category);

        catalogAuditService.record(
                actorUserId,
                "CATEGORY_CREATED",
                "CATEGORY",
                saved.getId(),
                null,
                Map.of("name", saved.getName(), "slug", saved.getSlug(), "active", saved.isActive()),
                "Category created",
                httpRequest
        );
        return toDto(saved, 0L, 0L);
    }

    @Transactional
    public CategoryManagementDto updateCategory(
            Long id,
            CategorySaveRequest req,
            Long actorUserId,
            HttpServletRequest httpRequest
    ) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + id));
        Map<String, Object> before = Map.of(
                "name", category.getName(),
                "slug", category.getSlug(),
                "active", category.isActive(),
                "displayOrder", category.getDisplayOrder()
        );

        String requestedSlug = StringUtils.hasText(req.getSlug()) ? req.getSlug() : category.getSlug();
        String slug = resolveUniqueSlug(requestedSlug, category.getId());
        if (req.getParentId() != null && req.getParentId().equals(id)) {
            throw new BadRequestException("A category cannot be its own parent");
        }
        applyFields(category, req, slug);
        Category saved = categoryRepository.save(category);

        long totalCount = productRepository.countByCategoryId(saved.getId());
        catalogAuditService.record(
                actorUserId,
                "CATEGORY_UPDATED",
                "CATEGORY",
                saved.getId(),
                before,
                Map.of("name", saved.getName(), "slug", saved.getSlug(), "active", saved.isActive(), "displayOrder", saved.getDisplayOrder()),
                "Category updated",
                httpRequest
        );
        return toDto(saved, totalCount, totalCount);
    }

    @Transactional
    public CategoryManagementDto updateCategoryStatus(
            Long id,
            boolean active,
            Long actorUserId,
            HttpServletRequest httpRequest
    ) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + id));
        boolean previous = category.isActive();
        category.setActive(active);
        Category saved = categoryRepository.save(category);

        long totalCount = productRepository.countByCategoryId(saved.getId());
        catalogAuditService.record(
                actorUserId,
                "CATEGORY_STATUS_CHANGED",
                "CATEGORY",
                saved.getId(),
                Map.of("active", previous),
                Map.of("active", saved.isActive()),
                active ? "Category activated" : "Category deactivated",
                httpRequest
        );
        return toDto(saved, totalCount, active ? totalCount : 0L);
    }

    @Transactional
    public void deleteCategorySafely(Long id, Long actorUserId, HttpServletRequest httpRequest) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + id));
        long productCount = productRepository.countByCategoryId(id);
        if (productCount > 0) {
            throw new BadRequestException(
                    "Cannot delete category with " + productCount + " linked product(s). Deactivate it instead.");
        }
        if (categoryRepository.existsByParentId(id)) {
            throw new BadRequestException("Cannot delete a parent category that still has subcategories.");
        }
        categoryRepository.delete(category);
        catalogAuditService.record(
                actorUserId,
                "CATEGORY_DELETED",
                "CATEGORY",
                id,
                Map.of("name", category.getName(), "slug", category.getSlug()),
                null,
                "Unused category removed",
                httpRequest
        );
    }

    private void applyFields(Category category, CategorySaveRequest req, String slug) {
        if (req.getParentId() != null) {
            Category parent = categoryRepository.findById(req.getParentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Parent category not found: " + req.getParentId()));
            category.setParent(parent);
        } else {
            category.setParent(null);
        }
        category.setName(req.getName().trim());
        category.setSlug(slug);
        category.setDescription(StringUtils.hasText(req.getDescription()) ? req.getDescription().trim() : null);
        category.setImageUrl(StringUtils.hasText(req.getImageUrl()) ? req.getImageUrl().trim() : null);
        category.setDisplayOrder(req.getDisplayOrder() != null ? req.getDisplayOrder() : 0);
        category.setActive(req.getActive() == null || req.getActive());
    }

    private String resolveUniqueSlug(String raw, Long excludeId) {
        String baseSlug = raw.trim().toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
        if (!StringUtils.hasText(baseSlug)) {
            baseSlug = "vegetable-category";
        }
        String candidate = baseSlug;
        int suffix = 1;
        while (true) {
            var existing = categoryRepository.findBySlug(candidate);
            if (existing.isEmpty() || (excludeId != null && existing.get().getId().equals(excludeId))) {
                return candidate;
            }
            if (excludeId == null && suffix > 50) {
                throw new DuplicateResourceException("Unable to allocate unique category slug for " + baseSlug);
            }
            candidate = baseSlug + "-" + suffix++;
        }
    }

    private Map<Long, Long> toCountMap(List<Object[]> rows) {
        Map<Long, Long> map = new HashMap<>();
        if (rows != null) {
            for (Object[] row : rows) {
                map.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
            }
        }
        return map;
    }

    private CategoryManagementDto toDto(Category cat, long totalCount, long activeCount) {
        return CategoryManagementDto.builder()
                .id(cat.getId())
                .parentId(cat.getParent() != null ? cat.getParent().getId() : null)
                .parentName(cat.getParent() != null ? cat.getParent().getName() : null)
                .name(cat.getName())
                .slug(cat.getSlug())
                .description(cat.getDescription())
                .imageUrl(cat.getImageUrl())
                .displayOrder(cat.getDisplayOrder())
                .active(cat.isActive())
                .totalProductCount(totalCount)
                .activeProductCount(activeCount)
                .createdAt(cat.getCreatedAt())
                .updatedAt(cat.getUpdatedAt())
                .build();
    }
}
