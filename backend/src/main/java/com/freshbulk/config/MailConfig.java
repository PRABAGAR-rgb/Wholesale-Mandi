package com.freshbulk.config;

import jakarta.annotation.PostConstruct;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.util.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;
import java.util.List;

/**
 * Centralized email service, Gmail SMTP, OTP, and retry configuration properties.
 * Fails securely on invalid production SMTP settings while keeping dev non-blocking.
 */
@Configuration
@ConfigurationProperties(prefix = "app.mail")
public class MailConfig {

    private static final Logger log = LoggerFactory.getLogger(MailConfig.class);

    private final Environment environment;

    public MailConfig(Environment environment) {
        this.environment = environment;
    }

    private boolean enabled = false;
    private String fromAddress = "";
    private String fromName = "Arun Wholesale Mandi";
    private String replyTo = "";
    private String businessNotificationEmail = "";
    private String frontendUrl = "http://localhost:5173";

    private int otpLength = 6;
    private int verificationOtpExpiryMinutes = 10;
    private int passwordResetOtpExpiryMinutes = 10;
    private int otpResendCooldownSeconds = 60;
    private int otpMaxAttempts = 5;
    private String otpSecret = "";
    private String payloadEncryptionKey = "";

    private int maxRetryAttempts = 3;
    private int retryDelaySeconds = 60;
    private long schedulerDelayMs = 10_000L;
    private boolean loginAlertEnabled = true;
    private long maxAttachmentBytes = 5_242_880L;
    private String allowedTestRecipients = "";

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getFromAddress() {
        return fromAddress;
    }

    public void setFromAddress(String fromAddress) {
        this.fromAddress = fromAddress;
    }

    public String getFromName() {
        return fromName;
    }

    public void setFromName(String fromName) {
        this.fromName = fromName;
    }

    public String getReplyTo() {
        return replyTo;
    }

    public void setReplyTo(String replyTo) {
        this.replyTo = replyTo;
    }

    public String getBusinessNotificationEmail() {
        return businessNotificationEmail;
    }

    public void setBusinessNotificationEmail(String businessNotificationEmail) {
        this.businessNotificationEmail = businessNotificationEmail;
    }

    public String getFrontendUrl() {
        return frontendUrl;
    }

    public void setFrontendUrl(String frontendUrl) {
        this.frontendUrl = frontendUrl;
    }

    public int getOtpLength() {
        return otpLength;
    }

    public void setOtpLength(int otpLength) {
        this.otpLength = otpLength;
    }

    public int getVerificationOtpExpiryMinutes() {
        return verificationOtpExpiryMinutes;
    }

    public void setVerificationOtpExpiryMinutes(int verificationOtpExpiryMinutes) {
        this.verificationOtpExpiryMinutes = verificationOtpExpiryMinutes;
    }

    public int getPasswordResetOtpExpiryMinutes() {
        return passwordResetOtpExpiryMinutes;
    }

    public void setPasswordResetOtpExpiryMinutes(int passwordResetOtpExpiryMinutes) {
        this.passwordResetOtpExpiryMinutes = passwordResetOtpExpiryMinutes;
    }

    public int getOtpResendCooldownSeconds() {
        return otpResendCooldownSeconds;
    }

    public void setOtpResendCooldownSeconds(int otpResendCooldownSeconds) {
        this.otpResendCooldownSeconds = otpResendCooldownSeconds;
    }

    public int getOtpMaxAttempts() {
        return otpMaxAttempts;
    }

    public void setOtpMaxAttempts(int otpMaxAttempts) {
        this.otpMaxAttempts = otpMaxAttempts;
    }

    public String getOtpSecret() {
        return otpSecret;
    }

    public void setOtpSecret(String otpSecret) {
        this.otpSecret = otpSecret;
    }

    public String getPayloadEncryptionKey() {
        return payloadEncryptionKey;
    }

    public void setPayloadEncryptionKey(String payloadEncryptionKey) {
        this.payloadEncryptionKey = payloadEncryptionKey;
    }

    public int getMaxRetryAttempts() {
        return maxRetryAttempts;
    }

    public void setMaxRetryAttempts(int maxRetryAttempts) {
        this.maxRetryAttempts = maxRetryAttempts;
    }

    public int getRetryDelaySeconds() {
        return retryDelaySeconds;
    }

    public void setRetryDelaySeconds(int retryDelaySeconds) {
        this.retryDelaySeconds = retryDelaySeconds;
    }

    public long getSchedulerDelayMs() {
        return schedulerDelayMs;
    }

    public void setSchedulerDelayMs(long schedulerDelayMs) {
        this.schedulerDelayMs = schedulerDelayMs;
    }

    public boolean isLoginAlertEnabled() {
        return loginAlertEnabled;
    }

    public void setLoginAlertEnabled(boolean loginAlertEnabled) {
        this.loginAlertEnabled = loginAlertEnabled;
    }

    public long getMaxAttachmentBytes() {
        return maxAttachmentBytes;
    }

    public void setMaxAttachmentBytes(long maxAttachmentBytes) {
        this.maxAttachmentBytes = maxAttachmentBytes;
    }

    public String getAllowedTestRecipients() {
        return allowedTestRecipients;
    }

    public void setAllowedTestRecipients(String allowedTestRecipients) {
        this.allowedTestRecipients = allowedTestRecipients;
    }

    public String getEffectiveFromAddress() {
        if (StringUtils.hasText(fromAddress)) {
            return fromAddress.trim();
        }
        String mailUsername = environment.getProperty("spring.mail.username", "");
        return StringUtils.hasText(mailUsername) ? mailUsername.trim() : "";
    }

    public String getEffectiveBusinessNotificationEmail() {
        if (StringUtils.hasText(businessNotificationEmail)) {
            return businessNotificationEmail.trim();
        }
        return getEffectiveFromAddress();
    }

    public List<String> getAllowedTestRecipientList() {
        if (!StringUtils.hasText(allowedTestRecipients)) {
            return List.of();
        }
        return Arrays.stream(allowedTestRecipients.split(","))
                .map(value -> value.trim())
                .filter(StringUtils::hasText)
                .map(s -> s.toLowerCase(java.util.Locale.ROOT))
                .toList();
    }

    @PostConstruct
    @SuppressWarnings("unused")
    public void validateConfiguration() {
        String host = environment != null ? environment.getProperty("spring.mail.host", "") : "";
        String username = environment != null ? environment.getProperty("spring.mail.username", "") : "";
        String password = environment != null ? environment.getProperty("spring.mail.password", "") : "";

        log.info("Email service enabled: {} (host={}, port={}, senderConfigured={})",
                enabled,
                StringUtils.hasText(host) ? host : "unset",
                environment != null ? environment.getProperty("spring.mail.port", "587") : "587",
                StringUtils.hasText(getEffectiveFromAddress()));

        if (environment != null && environment.acceptsProfiles(Profiles.of("prod")) && enabled) {
            if (!StringUtils.hasText(host)
                    || !StringUtils.hasText(username)
                    || !StringUtils.hasText(password)
                    || !StringUtils.hasText(getEffectiveFromAddress())) {
                throw new IllegalStateException(
                        "Invalid production mail configuration: MAIL_ENABLED=true requires MAIL_HOST, MAIL_USERNAME, MAIL_PASSWORD, and MAIL_FROM_ADDRESS."
                );
            }
        }
        if (enabled) {
            if (!StringUtils.hasText(username) || !StringUtils.hasText(password) || !StringUtils.hasText(getEffectiveFromAddress())) {
                log.warn("Mail credentials require verification: MAIL_ENABLED=true but username, password, or from-address is blank.");
            } else {
                log.info("SMTP configuration validated");
            }
        }
    }
}
