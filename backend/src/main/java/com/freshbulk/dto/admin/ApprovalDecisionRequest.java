package com.freshbulk.dto.admin;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ApprovalDecisionRequest {

    @Size(max = 500, message = "Reason must not exceed 500 characters")
    private String reason;
}
