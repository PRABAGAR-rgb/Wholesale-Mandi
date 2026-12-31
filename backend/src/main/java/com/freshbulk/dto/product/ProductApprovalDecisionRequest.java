package com.freshbulk.dto.product;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ProductApprovalDecisionRequest {

    @Size(max = 500, message = "Comments or rejection reason must not exceed 500 characters")
    private String reason;

    private Boolean activateOnApproval = Boolean.TRUE;
}
