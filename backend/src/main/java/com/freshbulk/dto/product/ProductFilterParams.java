package com.freshbulk.dto.product;

import com.freshbulk.enums.ProductUnit;
import com.freshbulk.enums.QualityGrade;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductFilterParams {

    private String query;
    private String categorySlug;
    private BigDecimal minPrice;
    private BigDecimal maxPrice;
    private QualityGrade qualityGrade;
    private Boolean availableOnly;
    private Boolean organicOnly;
    private Long supplierId;
    private ProductUnit unit;
    private BigDecimal maxMinOrderQuantity;
    private Boolean featuredOnly;
}
