package com.freshbulk.repository;

import com.freshbulk.entity.SecurityAuditLog;
import com.freshbulk.enums.SecurityEventType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;

public interface SecurityAuditLogRepository extends JpaRepository<SecurityAuditLog, Long> {

    @EntityGraph(attributePaths = {"user"})
    @Query("""
            SELECT l FROM SecurityAuditLog l
            WHERE (:eventType IS NULL OR l.eventType = :eventType)
              AND (:userId IS NULL OR l.user.id = :userId)
              AND (:fromDate IS NULL OR l.createdAt >= :fromDate)
              AND (:toDate IS NULL OR l.createdAt <= :toDate)
            ORDER BY l.createdAt DESC
            """)
    Page<SecurityAuditLog> searchLogs(
            @Param("eventType") SecurityEventType eventType,
            @Param("userId") Long userId,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate,
            Pageable pageable
    );
}
