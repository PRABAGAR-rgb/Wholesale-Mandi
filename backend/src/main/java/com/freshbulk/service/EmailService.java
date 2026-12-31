package com.freshbulk.service;

import com.freshbulk.config.MailConfig;
import com.freshbulk.exception.EmailDeliveryException;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailException;
import org.springframework.mail.MailParseException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Centralized MIME email transport service using JavaMailSender and Thymeleaf templates.
 * Validates recipients against header injection, enforces attachment caps, and classifies SMTP errors.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmailService {

    private static final Set<String> ALLOWED_ATTACHMENT_TYPES = Set.of(
            "application/pdf",
            "text/plain",
            "text/csv",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    );

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final EmailTemplateService templateService;
    private final MailConfig mailConfig;

    public void sendPlainTextEmail(String toEmail, String subject, String plainTextBody) {
        sendMimeInternal(List.of(toEmail), subject, plainTextBody, null, null, null, null);
    }

    public void sendHtmlEmail(String toEmail, String subject, String htmlBody, String plainTextFallback) {
        String textFallback = StringUtils.hasText(plainTextFallback)
                ? plainTextFallback
                : htmlBody.replaceAll("(?s)<[^>]+>", " ").trim();
        sendMimeInternal(List.of(toEmail), subject, textFallback, htmlBody, null, null, null);
    }

    public void sendTemplateEmail(
            List<String> recipients,
            String templateName,
            String subject,
            Map<String, Object> variables
    ) {
        EmailTemplateService.RenderedEmail rendered = templateService.render(templateName, subject, variables);
        sendMimeInternal(recipients, subject, rendered.plainText(), rendered.html(), null, null, null);
    }

    public void sendEmailWithAttachment(
            String toEmail,
            String subject,
            String htmlBody,
            String plainTextFallback,
            String attachmentFilename,
            byte[] attachmentBytes,
            String attachmentContentType
    ) {
        validateAttachment(attachmentFilename, attachmentBytes, attachmentContentType);
        String textFallback = StringUtils.hasText(plainTextFallback)
                ? plainTextFallback
                : htmlBody.replaceAll("(?s)<[^>]+>", " ").trim();
        sendMimeInternal(
                List.of(toEmail),
                subject,
                textFallback,
                htmlBody,
                attachmentFilename,
                attachmentBytes,
                attachmentContentType
        );
    }

    public SmtpConnectionResult testSmtpConnection() {
        if (!mailConfig.isEnabled()) {
            return new SmtpConnectionResult("DISABLED", "Email delivery is disabled (MAIL_ENABLED=false)");
        }
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            return new SmtpConnectionResult("UNAVAILABLE", "JavaMailSender bean is unavailable");
        }
        if (!(mailSender instanceof JavaMailSenderImpl impl)) {
            return new SmtpConnectionResult("UNKNOWN", "Configured JavaMailSender does not expose testConnection()");
        }
        normalizeGmailAppPassword(impl);
        if (!StringUtils.hasText(impl.getHost())) {
            return new SmtpConnectionResult("UNCONFIGURED", "MAIL_HOST is missing");
        }
        if (!StringUtils.hasText(impl.getUsername()) || !StringUtils.hasText(impl.getPassword())) {
            return new SmtpConnectionResult("MISSING_CREDENTIALS", "MAIL_USERNAME or MAIL_PASSWORD is empty");
        }
        try {
            impl.testConnection();
            log.info("SMTP connection test succeeded against {}:{}", impl.getHost(), impl.getPort());
            return new SmtpConnectionResult("CONNECTED", "Authenticated with SMTP server " + impl.getHost() + ":" + impl.getPort());
        } catch (jakarta.mail.AuthenticationFailedException ex) {
            log.error("SMTP authentication failed during connection test");
            return new SmtpConnectionResult("SMTP_AUTH_FAILED", "Gmail/SMTP authentication failed. Verify MAIL_USERNAME and 16-character Google App Password.");
        } catch (jakarta.mail.MessagingException ex) {
            String msg = ex.getMessage() != null ? ex.getMessage().toLowerCase(Locale.ROOT) : "";
            if (msg.contains("timed out") || msg.contains("timeout")) {
                return new SmtpConnectionResult("SMTP_TIMEOUT", "Connection to SMTP server timed out");
            }
            if (msg.contains("unknownhost") || msg.contains("could not connect")) {
                return new SmtpConnectionResult("SMTP_HOST_UNREACHABLE", "Unable to reach SMTP host/port");
            }
            return new SmtpConnectionResult("SMTP_CONNECTION_FAILED", sanitizeExceptionSummary(ex));
        }
    }

    private void normalizeGmailAppPassword(JavaMailSender sender) {
        if (sender instanceof JavaMailSenderImpl impl
                && "smtp.gmail.com".equalsIgnoreCase(impl.getHost())
                && impl.getPassword() != null
                && impl.getPassword().contains(" ")) {
            impl.setPassword(impl.getPassword().replaceAll("\\s+", ""));
        }
    }

    public record SmtpConnectionResult(String status, String message) {
    }

    private void sendMimeInternal(
            List<String> rawRecipients,
            String subject,
            String plainTextBody,
            String htmlBody,
            String attachmentFilename,
            byte[] attachmentBytes,
            String attachmentContentType
    ) {
        if (!mailConfig.isEnabled()) {
            throw new EmailDeliveryException("MAIL_DISABLED", "Email delivery is disabled (MAIL_ENABLED=false)", false);
        }

        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            throw new EmailDeliveryException("MAIL_SENDER_UNAVAILABLE", "JavaMailSender is not configured", false);
        }
        normalizeGmailAppPassword(mailSender);

        if (rawRecipients == null || rawRecipients.isEmpty()) {
            throw new EmailDeliveryException("INVALID_RECIPIENT", "At least one recipient email is required", true);
        }

        String safeSubject = sanitizeHeader(subject, "Subject");
        String[] recipients = rawRecipients.stream()
                .map(r -> sanitizeEmailAddress(r))
                .toArray(String[]::new);

        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            boolean multipart = htmlBody != null || attachmentBytes != null;
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, multipart, StandardCharsets.UTF_8.name());

            String fromAddr = mailConfig.getEffectiveFromAddress();
            if (StringUtils.hasText(fromAddr)) {
                String safeFrom = sanitizeEmailAddress(fromAddr);
                if (StringUtils.hasText(mailConfig.getFromName())) {
                    helper.setFrom(new InternetAddress(safeFrom, sanitizeHeader(mailConfig.getFromName(), "FromName"), StandardCharsets.UTF_8.name()));
                } else {
                    helper.setFrom(safeFrom);
                }
            }
            if (StringUtils.hasText(mailConfig.getReplyTo())) {
                helper.setReplyTo(sanitizeEmailAddress(mailConfig.getReplyTo()));
            }

            helper.setTo(recipients);
            helper.setSubject(safeSubject);
            if (htmlBody != null) {
                helper.setText(plainTextBody != null ? plainTextBody : safeSubject, htmlBody);
            } else {
                helper.setText(plainTextBody != null ? plainTextBody : safeSubject, false);
            }

            if (attachmentBytes != null && StringUtils.hasText(attachmentFilename)) {
                String safeFile = sanitizeHeader(attachmentFilename, "AttachmentFilename").replaceAll("[\\\\/]", "_");
                helper.addAttachment(safeFile, new ByteArrayResource(attachmentBytes), attachmentContentType);
            }

            log.info("SMTP submission started subject='{}' recipientCount={}", safeSubject, recipients.length);
            mailSender.send(mimeMessage);
            log.info("SMTP submission accepted subject='{}' recipientCount={}", safeSubject, recipients.length);
        } catch (MailAuthenticationException ex) {
            log.error("SMTP authentication failed");
            throw new EmailDeliveryException("SMTP_AUTH_FAILED", "SMTP authentication failed", true, ex);
        } catch (MailParseException | IllegalArgumentException | UnsupportedEncodingException ex) {
            throw new EmailDeliveryException("INVALID_EMAIL_DATA", "Invalid email format or header rejected", true, ex);
        } catch (MailSendException ex) {
            boolean permanent = isLikelyPermanentSmtpFailure(ex);
            String code = permanent ? "PERMANENT_RECIPIENT_ERROR" : "SMTP_TRANSIENT_FAILURE";
            throw new EmailDeliveryException(code, sanitizeExceptionSummary(ex), permanent, ex);
        } catch (MailException | MessagingException ex) {
            throw new EmailDeliveryException("SMTP_SEND_FAILURE", sanitizeExceptionSummary(ex), false, ex);
        }
    }

    private void validateAttachment(String filename, byte[] bytes, String contentType) {
        if (!StringUtils.hasText(filename) || bytes == null || bytes.length == 0) {
            throw new EmailDeliveryException("INVALID_ATTACHMENT", "Attachment filename and content are required", true);
        }
        if (bytes.length > mailConfig.getMaxAttachmentBytes()) {
            throw new EmailDeliveryException("ATTACHMENT_TOO_LARGE", "Attachment exceeds maximum allowed size", true);
        }
        if (!StringUtils.hasText(contentType)
                || !ALLOWED_ATTACHMENT_TYPES.contains(contentType.trim().toLowerCase(Locale.ROOT))) {
            throw new EmailDeliveryException("UNSUPPORTED_ATTACHMENT_TYPE", "Unsupported attachment content type", true);
        }
    }

    private String sanitizeEmailAddress(String raw) {
        if (!StringUtils.hasText(raw)) {
            throw new EmailDeliveryException("INVALID_RECIPIENT", "Recipient address is blank", true);
        }
        String trimmed = raw.trim();
        if (trimmed.indexOf('\r') >= 0 || trimmed.indexOf('\n') >= 0 || trimmed.indexOf('\0') >= 0) {
            throw new EmailDeliveryException("HEADER_INJECTION_BLOCKED", "Illegal newline in email address", true);
        }
        if (!trimmed.contains("@") || trimmed.length() > 255) {
            throw new EmailDeliveryException("INVALID_RECIPIENT", "Malformed email address", true);
        }
        return trimmed;
    }

    private String sanitizeHeader(String raw, String fieldName) {
        if (!StringUtils.hasText(raw)) {
            throw new EmailDeliveryException("INVALID_HEADER", fieldName + " must not be blank", true);
        }
        if (raw.indexOf('\r') >= 0 || raw.indexOf('\n') >= 0 || raw.indexOf('\0') >= 0) {
            throw new EmailDeliveryException("HEADER_INJECTION_BLOCKED", "Illegal control character in " + fieldName, true);
        }
        return raw.trim();
    }

    private boolean isLikelyPermanentSmtpFailure(MailSendException ex) {
        String msg = ex.getMessage() != null ? ex.getMessage().toLowerCase(Locale.ROOT) : "";
        return msg.contains("550 ") || msg.contains("551 ") || msg.contains("553 ") || msg.contains("invalid address");
    }

    private String sanitizeExceptionSummary(Throwable ex) {
        String msg = ex.getMessage();
        if (!StringUtils.hasText(msg)) {
            return ex.getClass().getSimpleName();
        }
        String cleaned = msg.replaceAll("[\\r\\n]+", " ").trim();
        return cleaned.length() > 240 ? cleaned.substring(0, 240) : cleaned;
    }
}
