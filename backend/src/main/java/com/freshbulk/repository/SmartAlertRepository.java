package com.freshbulk.repository;

import com.freshbulk.entity.SmartAlert;
import com.freshbulk.enums.AlertStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SmartAlertRepository extends JpaRepository<SmartAlert, Long> {
    Optional<SmartAlert> findByAlertCode(String alertCode);
    Optional<SmartAlert> findTopByDedupKeyOrderByCreatedAtDesc(String dedupKey);
    List<SmartAlert> findByAlertStatusInOrderByCreatedAtDesc(List<AlertStatus> statuses);
    List<SmartAlert> findTop100ByOrderByCreatedAtDesc();
}
