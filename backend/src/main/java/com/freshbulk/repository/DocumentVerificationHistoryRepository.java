package com.freshbulk.repository;

import com.freshbulk.entity.DocumentVerificationHistory;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DocumentVerificationHistoryRepository extends JpaRepository<DocumentVerificationHistory, Long> {

    @EntityGraph(attributePaths = {"document", "reviewer"})
    List<DocumentVerificationHistory> findByDeliveryPartnerIdOrderByCreatedAtDesc(Long deliveryPartnerId);
}
