package com.freshbulk.entity;

import com.freshbulk.enums.EmailStatus;
import com.freshbulk.enums.EmailType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
        name = "email_outbox",
        uniqueConstraints = @UniqueConstraint(name = "uk_email_outbox_event_id", columnNames = "event_id")
)
public class EmailOutbox extends CreatedAtEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Size(max = 100)
    @Column(name = "event_id", nullable = false, length = 100)
    private String eventId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", foreignKey = @ForeignKey(name = "fk_email_outbox_user"))
    private User user;

    @NotBlank
    @Size(max = 255)
    @Column(name = "recipient_email", nullable = false, length = 255)
    private String recipientEmail;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "email_type", nullable = false, length = 60)
    private EmailType emailType;

    @NotBlank
    @Size(max = 100)
    @Column(name = "template_name", nullable = false, length = 100)
    private String templateName;

    @NotBlank
    @Size(max = 255)
    @Column(name = "subject", nullable = false, length = 255)
    private String subject;

    @NotBlank
    @Column(name = "protected_template_payload", nullable = false, columnDefinition = "TEXT")
    private String protectedTemplatePayload;

    @Column(name = "contains_sensitive_otp", nullable = false)
    private boolean containsSensitiveOtp = false;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private EmailStatus status = EmailStatus.PENDING;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount = 0;

    @Column(name = "max_attempts", nullable = false)
    private int maxAttempts = 3;

    @NotNull
    @Column(name = "next_attempt_at", nullable = false)
    private Instant nextAttemptAt = Instant.now();

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Size(max = 80)
    @Column(name = "last_error_code", length = 80)
    private String lastErrorCode;

    @Size(max = 500)
    @Column(name = "last_error_message", length = 500)
    private String lastErrorMessage;

    @Column(name = "locked_at")
    private Instant lockedAt;

    @Column(name = "processed_at")
    private Instant processedAt;
}
