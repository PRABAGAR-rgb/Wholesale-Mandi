package com.freshbulk.dto.email;

import com.freshbulk.enums.EmailStatus;
import com.freshbulk.enums.EmailType;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class EmailLogDto {
    private Long id;
    private Long outboxId;
    private String recipientReference;
    private EmailType emailType;
    private String templateName;
    private String subject;
    private EmailStatus status;
    private int attemptCount;
    private String errorCode;
    private String errorSummary;
    private Instant createdAt;
    private Instant sentAt;
    private boolean retryable;
}
