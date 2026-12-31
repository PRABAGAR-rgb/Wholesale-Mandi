package com.freshbulk.repository;

import com.freshbulk.entity.InventoryRiskRecord;
import com.freshbulk.enums.InventoryRiskLevel;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface InventoryRiskRecordRepository extends JpaRepository<InventoryRiskRecord, Long> {
    Optional<InventoryRiskRecord> findByInventoryBatchIdAndAssessmentDate(Long inventoryBatchId, LocalDate assessmentDate);

    @EntityGraph(attributePaths = {"inventoryBatch", "product"})
    List<InventoryRiskRecord> findByAssessmentDateAndRiskLevelInOrderByAtRiskValueDesc(
            LocalDate assessmentDate, List<InventoryRiskLevel> riskLevels);

    @EntityGraph(attributePaths = {"inventoryBatch", "product"})
    List<InventoryRiskRecord> findTop100ByOrderByAssessmentDateDescAtRiskValueDesc();
}
