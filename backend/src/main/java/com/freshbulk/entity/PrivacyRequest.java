package com.freshbulk.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "privacy_requests")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PrivacyRequest extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "request_code", nullable = false, unique = true, length = 64)
    private String requestCode;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "request_type", nullable = false, length = 30)
    private String requestType;

    @Builder.Default
    @Column(name = "request_status", nullable = false, length = 30)
    private String requestStatus = "PENDING";

    @Column(name = "reason", length = 1000)
    private String reason;

    @Column(name = "resolution_notes", length = 1000)
    private String resolutionNotes;

    @Column(name = "processed_by")
    private Long processedBy;

    @Column(name = "processed_at")
    private Instant processedAt;

    @Version
    @Builder.Default
    private Long version = 0L;
}
