package com.freshbulk.dto.product;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductImageDto {

    private Long id;
    private String imageUrl;
    private String altText;
    private Integer displayOrder;
    private boolean primary;
}
