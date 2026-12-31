package com.freshbulk.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
        name = "kyc_reminder_logs",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_kyc_reminder_dedup",
                columnNames = {"document_id", "reminder_type", "threshold_days"}
        )
)
public class KycReminderLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "document_id", nullable = false, foreignKey = @ForeignKey(name = "fk_kyc_reminder_doc"))
    private DeliveryPartnerDocument document;

    @NotBlank
    @Size(max = 40)
    @Column(name = "reminder_type", nullable = false, length = 40)
    private String reminderType;

    @Column(name = "threshold_days", nullable = false)
    private int thresholdDays;

    @NotNull
    @Column(name = "sent_at", nullable = false)
    private Instant sentAt = Instant.now();
}
