package com.freshbulk.dto.category;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CategorySaveRequest {

    @NotBlank(message = "Category name is required")
    @Size(max = 120, message = "Category name must not exceed 120 characters")
    private String name;

    @Size(max = 140, message = "Slug must not exceed 140 characters")
    private String slug;

    private Long parentId;

    @Size(max = 2000)
    private String description;

    @Size(max = 500)
    private String imageUrl;

    @Min(value = 0, message = "Display order cannot be negative")
    private Integer displayOrder = 0;

    private Boolean active = Boolean.TRUE;
}
