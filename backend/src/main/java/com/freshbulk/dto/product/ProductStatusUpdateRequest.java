package com.freshbulk.dto.product;

import com.freshbulk.enums.ProductStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ProductStatusUpdateRequest {

    @NotNull(message = "Product status is required")
    private ProductStatus status;

    @Size(max = 500)
    private String reason;
}
