package com.freshbulk.dto.checkout;

import com.freshbulk.enums.DeliveryMethod;
import com.freshbulk.enums.PaymentMethod;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;

@Data
public class CheckoutQuoteRequest {

    private Long addressId;

    @NotNull(message = "Delivery method is required")
    private DeliveryMethod deliveryMethod = DeliveryMethod.STANDARD;

    private PaymentMethod paymentMethod = PaymentMethod.CASH_ON_DELIVERY;

    private LocalDate scheduledDeliveryDate;

    private Long deliverySlotId;
}
