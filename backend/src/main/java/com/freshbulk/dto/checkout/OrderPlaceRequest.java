package com.freshbulk.dto.checkout;

import com.freshbulk.enums.DeliveryMethod;
import com.freshbulk.enums.PaymentMethod;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

@Data
public class OrderPlaceRequest {

    @NotBlank(message = "Quote token is required")
    @Size(max = 64)
    private String quoteToken;

    @NotBlank(message = "Idempotency key is required")
    @Size(max = 100)
    private String idempotencyKey;

    private Long addressId;

    private Long billingAddressId;

    @NotNull(message = "Delivery method is required")
    private DeliveryMethod deliveryMethod = DeliveryMethod.STANDARD;

    @NotNull(message = "Payment method is required")
    private PaymentMethod paymentMethod = PaymentMethod.CASH_ON_DELIVERY;

    private LocalDate scheduledDeliveryDate;

    private Long deliverySlotId;

    @Size(max = 500)
    private String customerNotes;

    @Size(max = 500)
    private String deliveryInstructions;
}
