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

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
        name = "payment_due_reminders",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_pdr_unique",
                columnNames = {"party_type", "reference_id", "reminder_kind", "reminder_date"}
        )
)
public class PaymentDueReminder extends CreatedAtEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Size(max = 20)
    @Column(name = "party_type", nullable = false, length = 20)
    private String partyType;

    @NotNull
    @Column(name = "party_id", nullable = false)
    private Long partyId;

    @NotBlank
    @Size(max = 40)
    @Column(name = "reference_type", nullable = false, length = 40)
    private String referenceType;

    @NotNull
    @Column(name = "reference_id", nullable = false)
    private Long referenceId;

    @NotBlank
    @Size(max = 20)
    @Column(name = "reminder_kind", nullable = false, length = 20)
    private String reminderKind;

    @NotNull
    @Column(name = "reminder_date", nullable = false)
    private LocalDate reminderDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "email_outbox_id", foreignKey = @ForeignKey(name = "fk_pdr_outbox"))
    private EmailOutbox emailOutbox;
}
