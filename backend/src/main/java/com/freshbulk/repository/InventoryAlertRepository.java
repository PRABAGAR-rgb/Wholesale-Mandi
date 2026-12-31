package com.freshbulk.repository;

import com.freshbulk.entity.InventoryAlert;
import com.freshbulk.enums.AlertStatus;
import com.freshbulk.enums.InventoryAlertType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface InventoryAlertRepository extends JpaRepository<InventoryAlert, Long> {

    Optional<InventoryAlert> findFirstByProductIdAndAlertTypeAndAlertStatus(
            Long productId,
            InventoryAlertType alertType,
            AlertStatus alertStatus
    );

    Optional<InventoryAlert> findFirstByInventoryBatchIdAndAlertTypeAndAlertStatus(
            Long batchId,
            InventoryAlertType alertType,
            AlertStatus alertStatus
    );

    List<InventoryAlert> findByProductIdAndAlertTypeAndAlertStatus(
            Long productId,
            InventoryAlertType alertType,
            AlertStatus alertStatus
    );

    @EntityGraph(attributePaths = {"product", "supplier", "inventoryBatch"})
    @Query("""
            SELECT a FROM InventoryAlert a
            WHERE (:supplierId IS NULL OR a.supplier.id = :supplierId)
              AND (:alertType IS NULL OR a.alertType = :alertType)
              AND (:alertStatus IS NULL OR a.alertStatus = :alertStatus)
            ORDER BY a.createdAt DESC
            """)
    Page<InventoryAlert> searchAlerts(
            @Param("supplierId") Long supplierId,
            @Param("alertType") InventoryAlertType alertType,
            @Param("alertStatus") AlertStatus alertStatus,
            Pageable pageable
    );

    long countByAlertStatus(AlertStatus alertStatus);

    long countBySupplierIdAndAlertStatus(Long supplierId, AlertStatus alertStatus);
}
