package com.freshbulk.dto.checkout;

import com.freshbulk.dto.address.AddressDto;
import com.freshbulk.dto.cart.CartItemDto;
import com.freshbulk.dto.delivery.ServiceabilityResponse;
import com.freshbulk.enums.DeliveryMethod;
import com.freshbulk.enums.PaymentMethod;
import com.freshbulk.enums.QuoteStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CheckoutQuoteDto {
    private Long id;
    private String quoteToken;
    private QuoteStatus status;
    private DeliveryMethod deliveryMethod;
    private PaymentMethod paymentMethod;
    private LocalDate scheduledDeliveryDate;
    private Long deliverySlotId;
    private String scheduledSlotLabel;
    private AddressDto deliveryAddress;
    private ServiceabilityResponse serviceability;
    private BigDecimal baseSubtotal;
    private BigDecimal subtotal;
    private BigDecimal discountAmount;
    private BigDecimal taxAmount;
    private BigDecimal deliveryCharge;
    private BigDecimal totalAmount;
    private String currency;
    private Instant expiresAt;
    private boolean eligibleToPlaceOrder;
    private List<String> blockingReasons;
    private List<CartItemDto> items;
}
