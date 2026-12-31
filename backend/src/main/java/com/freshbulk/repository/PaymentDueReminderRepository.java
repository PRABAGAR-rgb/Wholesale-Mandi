package com.freshbulk.repository;

import com.freshbulk.entity.PaymentDueReminder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;

public interface PaymentDueReminderRepository extends JpaRepository<PaymentDueReminder, Long> {
    boolean existsByPartyTypeAndReferenceIdAndReminderKindAndReminderDate(
            String partyType, Long referenceId, String reminderKind, LocalDate reminderDate);
}
