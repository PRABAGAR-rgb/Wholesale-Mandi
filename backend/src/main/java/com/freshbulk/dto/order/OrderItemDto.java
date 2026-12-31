package com.freshbulk.dto.order;

import com.freshbulk.enums.FulfillmentStatus;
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
public class OrderItemDto {
    private Long id;
    private Long productId;
    private String productSlug;
    private Long supplierId;
    private String supplierName;
    private Long fulfillmentId;
    private String productNameSnapshot;
    private String skuSnapshot;
    private String productImageUrl;
    private QualityGrade qualityGradeSnapshot;
    private BigDecimal quantity;
    private ProductUnit unit;
    private BigDecimal baseUnitPrice;
    private BigDecimal unitPrice;
    private BigDecimal discountAmount;
    private BigDecimal taxRate;
    private BigDecimal taxAmount;
    private BigDecimal totalPrice;
    private FulfillmentStatus fulfillmentStatus;
}
