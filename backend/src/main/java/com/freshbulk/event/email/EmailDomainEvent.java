package com.freshbulk.event.email;

import com.freshbulk.enums.EmailType;

import java.util.Map;

/**
 * Reusable contract for domain email triggers (including future order/payment/invoice/delivery events).
 */
public interface EmailDomainEvent {

    String getEventId();

    Long getUserId();

    String getRecipientEmail();

    EmailType getEmailType();

    String getTemplateName();

    String getSubject();

    Map<String, Object> getTemplateVariables();

    default boolean containsSensitiveOtp() {
        return false;
    }
}
