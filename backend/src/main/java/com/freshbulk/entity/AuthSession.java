package com.freshbulk.entity;

import com.freshbulk.enums.AuthSessionStatus;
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

/**
 * Tab-independent, server-side authentication session with refresh token rotation
 * and replay detection.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
        name = "auth_sessions",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_auth_sessions_identifier", columnNames = "session_identifier"),
                @UniqueConstraint(name = "uk_auth_sessions_refresh_hash", columnNames = "refresh_token_hash")
        }
)
public class AuthSession extends CreatedAtEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, foreignKey = @ForeignKey(name = "fk_auth_sessions_user"))
    private User user;

    @NotBlank
    @Size(max = 64)
    @Column(name = "session_identifier", nullable = false, length = 64)
    private String sessionIdentifier;

    @NotBlank
    @Size(max = 64)
    @Column(name = "client_instance_id", nullable = false, length = 64)
    private String clientInstanceId;

    @NotBlank
    @Size(max = 128)
    @Column(name = "refresh_token_hash", nullable = false, length = 128)
    private String refreshTokenHash;

    @Size(max = 128)
    @Column(name = "previous_refresh_token_hash", length = 128)
    private String previousRefreshTokenHash;

    @NotBlank
    @Size(max = 64)
    @Column(name = "token_family_id", nullable = false, length = 64)
    private String tokenFamilyId;

    @Size(max = 120)
    @Column(name = "browser_label", length = 120)
    private String browserLabel;

    @Size(max = 200)
    @Column(name = "device_summary", length = 200)
    private String deviceSummary;

    @Size(max = 64)
    @Column(name = "ip_address", length = 64)
    private String ipAddress;

    @NotNull
    @Column(name = "last_activity_at", nullable = false)
    private Instant lastActivityAt;

    @NotNull
    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "replaced_at")
    private Instant replacedAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Size(max = 120)
    @Column(name = "revocation_reason", length = 120)
    private String revocationReason;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private AuthSessionStatus status = AuthSessionStatus.ACTIVE;
}
