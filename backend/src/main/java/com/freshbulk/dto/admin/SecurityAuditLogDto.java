package com.freshbulk.dto.admin;

import com.freshbulk.enums.SecurityEventStatus;
import com.freshbulk.enums.SecurityEventType;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class SecurityAuditLogDto {
    private Long id;
    private Long userId;
    private String userEmail;
    private SecurityEventType eventType;
    private SecurityEventStatus eventStatus;
    private String ipAddress;
    private String userAgent;
    private String description;
    private Instant createdAt;
}
