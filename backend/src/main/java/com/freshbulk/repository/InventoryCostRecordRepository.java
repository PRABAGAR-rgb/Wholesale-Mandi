package com.freshbulk.repository;

import com.freshbulk.entity.InventoryCostRecord;
import com.freshbulk.enums.InventoryCostRecordType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public interface InventoryCostRecordRepository extends JpaRepository<InventoryCostRecord, Long> {

    @Query("""
            SELECT COALESCE(SUM(r.totalCost), 0)
            FROM InventoryCostRecord r
            WHERE r.recordType = :type
              AND r.recordedAt BETWEEN :fromInstant AND :toInstant
            """)
    BigDecimal sumTotalCostByTypeBetween(
            @Param("type") InventoryCostRecordType type,
            @Param("fromInstant") Instant fromInstant,
            @Param("toInstant") Instant toInstant
    );

    List<InventoryCostRecord> findByOrderId(Long orderId);

    List<InventoryCostRecord> findByRecordTypeAndRecordedAtBetween(
            InventoryCostRecordType type,
            Instant fromInstant,
            Instant toInstant
    );
}
