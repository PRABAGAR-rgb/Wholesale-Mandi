package com.freshbulk.repository;

import com.freshbulk.entity.DeliveryAssignment;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DeliveryAssignmentRepository extends JpaRepository<DeliveryAssignment, Long> {
    @EntityGraph(attributePaths = {"deliveryPartner", "deliveryPartner.user", "previousPartner", "actorUser"})
    List<DeliveryAssignment> findByDeliveryIdOrderByCreatedAtAsc(Long deliveryId);
}
