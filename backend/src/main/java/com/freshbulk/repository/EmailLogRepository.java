package com.freshbulk.repository;

import com.freshbulk.entity.EmailLog;
import com.freshbulk.enums.EmailStatus;
import com.freshbulk.enums.EmailType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface EmailLogRepository extends JpaRepository<EmailLog, Long> {

    Optional<EmailLog> findByOutboxId(Long outboxId);

    long countByStatus(EmailStatus status);

    Optional<EmailLog> findTopByStatusOrderBySentAtDesc(EmailStatus status);

    Optional<EmailLog> findTopByStatusInOrderByCreatedAtDesc(List<EmailStatus> statuses);

    @Query("""
            SELECT l FROM EmailLog l
            WHERE (:status IS NULL OR l.status = :status)
              AND (:emailType IS NULL OR l.emailType = :emailType)
              AND (:fromDate IS NULL OR l.createdAt >= :fromDate)
              AND (:toDate IS NULL OR l.createdAt <= :toDate)
              AND (:search IS NULL OR LOWER(l.subject) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(l.recipientReference) LIKE LOWER(CONCAT('%', :search, '%')))
            ORDER BY l.createdAt DESC
            """)
    Page<EmailLog> searchLogs(
            @Param("status") EmailStatus status,
            @Param("emailType") EmailType emailType,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate,
            @Param("search") String search,
            Pageable pageable
    );

    @Query("SELECT l.emailType, COUNT(l) FROM EmailLog l GROUP BY l.emailType ORDER BY COUNT(l) DESC")
    List<Object[]> countGroupedByType();
}
