package com.freshbulk.exception;

import lombok.Getter;

/**
 * Thrown when SMTP delivery fails or cannot proceed, carrying sanitized transient classification.
 */
@Getter
public class EmailDeliveryException extends RuntimeException {

    private final String errorCode;
    private final boolean permanentFailure;

    public EmailDeliveryException(String errorCode, String message, boolean permanentFailure) {
        super(message);
        this.errorCode = errorCode;
        this.permanentFailure = permanentFailure;
    }

    public EmailDeliveryException(String errorCode, String message, boolean permanentFailure, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
        this.permanentFailure = permanentFailure;
    }
}
