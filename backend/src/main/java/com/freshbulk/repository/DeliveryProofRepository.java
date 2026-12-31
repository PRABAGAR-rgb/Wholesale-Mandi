package com.freshbulk.repository;

import com.freshbulk.entity.DeliveryProof;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DeliveryProofRepository extends JpaRepository<DeliveryProof, Long> {
    List<DeliveryProof> findByDeliveryIdOrderByCreatedAtDesc(Long deliveryId);
}
