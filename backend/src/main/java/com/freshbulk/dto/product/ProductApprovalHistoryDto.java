package com.freshbulk.dto.product;

import com.freshbulk.enums.ProductApprovalAction;
import com.freshbulk.enums.ProductStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductApprovalHistoryDto {

    private Long id;
    private ProductApprovalAction action;
    private ProductStatus previousStatus;
    private ProductStatus newStatus;
    private String reviewedByName;
    private String comments;
    private Instant createdAt;
}
