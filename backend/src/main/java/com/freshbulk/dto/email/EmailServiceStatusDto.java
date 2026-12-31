package com.freshbulk.dto.email;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;

@Data
@Builder
public class EmailServiceStatusDto {
    private boolean mailEnabled;
    private boolean developmentMode;
    private boolean smtpHostConfigured;
    private boolean smtpCredentialsConfigured;
    private String smtpHost;
    private int smtpPort;
    private boolean smtpAuthEnabled;
    private boolean startTlsRequired;
    private String senderName;
    private String senderAddressMasked;
    private String replyToMasked;
    private String businessNotificationEmailMasked;
    private String smtpConnectionStatus;
    private String smtpConnectionMessage;
    private boolean schedulerEnabled;
    private long schedulerIntervalSeconds;
    private Instant lastSuccessfulSentAt;
    private String lastFailureErrorCode;
    private String lastFailureSummary;
    private int maxRetryAttempts;
    private int retryDelaySeconds;
    private int otpExpiryMinutes;
    private int resendCooldownSeconds;
    private List<String> allowedTestRecipients;
    private String statusMessage;
}
