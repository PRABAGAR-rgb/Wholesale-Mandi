package com.freshbulk.event.email;

import java.math.BigDecimal;

/**
 * Contract stub for future Phase 5+ order, payment, invoice, and delivery email events.
 * Not triggered until order, payment, invoice, or delivery workflows are implemented.
 */
public interface CommerceEmailEventPublisher {

    void onOrderPlaced(Long userId, String recipientEmail, String customerName, String orderNumber, BigDecimal totalAmount);

    void onOrderStatusUpdated(Long userId, String recipientEmail, String customerName, String orderNumber, String status);

    void onPaymentConfirmed(Long userId, String recipientEmail, String customerName, String orderNumber, String transactionRef, BigDecimal amount);

    void onInvoiceGenerated(Long userId, String recipientEmail, String customerName, String orderNumber, String invoiceNumber, byte[] pdfBytes);

    void onDeliveryCompleted(Long userId, String recipientEmail, String customerName, String orderNumber, String trackingNumber);
}
