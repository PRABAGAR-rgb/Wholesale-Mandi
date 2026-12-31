package com.freshbulk.repository;

import com.freshbulk.entity.EmailOutbox;
import com.freshbulk.enums.EmailStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface EmailOutboxRepository extends JpaRepository<EmailOutbox, Long> {

    boolean existsByEventId(String eventId);

    Optional<EmailOutbox> findByEventId(String eventId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM EmailOutbox o WHERE o.id = :id")
    Optional<EmailOutbox> findWithLockById(@Param("id") Long id);

    @Query("SELECT o.id FROM EmailOutbox o WHERE o.status IN (:statuses) AND o.nextAttemptAt <= :now ORDER BY o.createdAt ASC")
    List<Long> findDueJobIds(@Param("statuses") List<EmailStatus> statuses, @Param("now") Instant now, Pageable pageable);

    @Query("SELECT o.id FROM EmailOutbox o WHERE o.status = 'PROCESSING' AND o.lockedAt <= :staleBefore")
    List<Long> findStaleProcessingJobIds(@Param("staleBefore") Instant staleBefore);

    @Query("SELECT o.id FROM EmailOutbox o WHERE o.containsSensitiveOtp = true AND o.expiresAt IS NOT NULL AND o.expiresAt <= :now AND o.status IN ('PENDING', 'FAILED')")
    List<Long> findExpiredPendingOtpJobIds(@Param("now") Instant now);
}
