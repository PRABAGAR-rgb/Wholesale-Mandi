package com.freshbulk.repository;

import com.freshbulk.entity.ErpAuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;

public interface ErpAuditLogRepository extends JpaRepository<ErpAuditLog, Long> {

    @EntityGraph(attributePaths = {"actorUser"})
    Page<ErpAuditLog> findByResourceTypeAndResourceIdOrderByCreatedAtDesc(String resourceType, Long resourceId, Pageable pageable);

    @EntityGraph(attributePaths = {"actorUser"})
    Page<ErpAuditLog> findByResourceTypeInOrderByCreatedAtDesc(Collection<String> resourceTypes, Pageable pageable);

    @EntityGraph(attributePaths = {"actorUser"})
    Page<ErpAuditLog> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
