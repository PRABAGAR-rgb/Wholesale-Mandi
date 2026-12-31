package com.freshbulk.mapper;

import com.freshbulk.dto.category.CategoryDto;
import com.freshbulk.entity.Category;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class CategoryMapper {

    public CategoryDto toDto(Category category, long productCount, List<CategoryDto> subcategories) {
        return CategoryDto.builder()
                .id(category.getId())
                .parentId(category.getParent() != null ? category.getParent().getId() : null)
                .parentName(category.getParent() != null ? category.getParent().getName() : null)
                .parentSlug(category.getParent() != null ? category.getParent().getSlug() : null)
                .name(category.getName())
                .slug(category.getSlug())
                .description(category.getDescription())
                .imageUrl(category.getImageUrl())
                .displayOrder(category.getDisplayOrder())
                .productCount(productCount)
                .subcategories(subcategories == null ? List.of() : subcategories)
                .build();
    }
}
