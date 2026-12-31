package com.freshbulk.dto.order;

import com.freshbulk.enums.PaymentMethod;
import com.freshbulk.enums.PaymentStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentSummaryDto {
    private Long id;
    private String transactionReference;
    private PaymentMethod paymentMethod;
    private PaymentStatus paymentStatus;
    private BigDecimal amount;
    private String currency;
    private Instant collectedAt;
    private Instant paidAt;
    private String remarks;
    private Instant createdAt;
}
