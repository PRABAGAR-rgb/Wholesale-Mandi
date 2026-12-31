package com.freshbulk.dto.cart;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CartDto {
    private Long cartId;
    private int itemCount;
    private BigDecimal totalQuantity;
    private BigDecimal baseSubtotal;
    private BigDecimal wholesaleSubtotal;
    private BigDecimal totalDiscount;
    private BigDecimal taxAmount;
    private BigDecimal estimatedDeliveryCharge;
    private BigDecimal estimatedTotal;
    private String currency;
    private boolean checkoutEligible;
    private List<String> blockingMessages;
    private List<CartItemDto> items;
    private Instant updatedAt;
}
