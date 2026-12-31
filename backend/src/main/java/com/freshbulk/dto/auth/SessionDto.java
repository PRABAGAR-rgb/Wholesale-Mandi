package com.freshbulk.dto.auth;

import com.freshbulk.enums.AuthSessionStatus;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class SessionDto {
    private Long id;
    private String sessionIdentifier;
    private String tokenFamilyId;
    private String browserLabel;
    private String deviceSummary;
    private AuthSessionStatus status;
    private boolean current;
    private Instant createdAt;
    private Instant lastActivityAt;
    private Instant expiresAt;
}
