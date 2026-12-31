package com.freshbulk.dto.search;

import com.freshbulk.enums.ProductUnit;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductSuggestionDto {

    private Long id;
    private String name;
    private String slug;
    private String sku;
    private String categoryName;
    private ProductUnit baseUnit;
    private BigDecimal basePrice;
    private String primaryImageUrl;
}
