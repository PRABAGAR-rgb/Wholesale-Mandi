package com.freshbulk.repository;

import com.freshbulk.entity.KycReminderLog;
import org.springframework.data.jpa.repository.JpaRepository;

public interface KycReminderLogRepository extends JpaRepository<KycReminderLog, Long> {
    boolean existsByDocumentIdAndReminderTypeAndThresholdDays(Long documentId, String reminderType, int thresholdDays);
}
