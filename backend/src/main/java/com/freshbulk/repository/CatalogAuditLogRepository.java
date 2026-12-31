package com.freshbulk.repository;

import com.freshbulk.entity.CatalogAuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CatalogAuditLogRepository extends JpaRepository<CatalogAuditLog, Long> {

    @EntityGraph(attributePaths = {"actorUser"})
    @Query("""
            SELECT l FROM CatalogAuditLog l
            WHERE (:resourceType IS NULL OR l.resourceType = :resourceType)
              AND (:resourceId IS NULL OR l.resourceId = :resourceId)
            ORDER BY l.createdAt DESC
            """)
    Page<CatalogAuditLog> searchLogs(
            @Param("resourceType") String resourceType,
            @Param("resourceId") Long resourceId,
            Pageable pageable
    );
}
