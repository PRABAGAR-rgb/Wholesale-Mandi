package com.freshbulk.exception;

import com.freshbulk.enums.VerificationStatus;
import lombok.Getter;

@Getter
public class AccountNotApprovedException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    private final String errorCode;
    private final VerificationStatus verificationStatus;
    private final String rejectionReason;

    public AccountNotApprovedException(
            String message,
            String errorCode,
            VerificationStatus verificationStatus,
            String rejectionReason
    ) {
        super(message);
        this.errorCode = errorCode;
        this.verificationStatus = verificationStatus;
        this.rejectionReason = rejectionReason;
    }
}
