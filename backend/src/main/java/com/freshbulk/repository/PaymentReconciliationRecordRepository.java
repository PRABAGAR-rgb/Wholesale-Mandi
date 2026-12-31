package com.freshbulk.repository;

import com.freshbulk.entity.PaymentReconciliationRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentReconciliationRecordRepository extends JpaRepository<PaymentReconciliationRecord, Long> {
    @EntityGraph(attributePaths = {"payment", "order"})
    Page<PaymentReconciliationRecord> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
