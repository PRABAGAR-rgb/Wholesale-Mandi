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
@Table(name = "email_logs")
public class EmailLog extends CreatedAtEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "outbox_id", foreignKey = @ForeignKey(name = "fk_email_logs_outbox"))
    private EmailOutbox outbox;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", foreignKey = @ForeignKey(name = "fk_email_logs_user"))
    private User user;

    @NotBlank
    @Size(max = 255)
    @Column(name = "recipient_reference", nullable = false, length = 255)
    private String recipientReference;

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

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private EmailStatus status;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount = 0;

    @Size(max = 80)
    @Column(name = "error_code", length = 80)
    private String errorCode;

    @Size(max = 500)
    @Column(name = "error_summary", length = 500)
    private String errorSummary;

    @Column(name = "sent_at")
    private Instant sentAt;
}
