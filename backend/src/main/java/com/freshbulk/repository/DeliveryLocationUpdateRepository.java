package com.freshbulk.repository;

import com.freshbulk.entity.DeliveryLocationUpdate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DeliveryLocationUpdateRepository extends JpaRepository<DeliveryLocationUpdate, Long> {
    Optional<DeliveryLocationUpdate> findTopByDeliveryIdOrderByRecordedAtDesc(Long deliveryId);
    List<DeliveryLocationUpdate> findTop50ByDeliveryIdOrderByRecordedAtDesc(Long deliveryId);
    long countByDeliveryId(Long deliveryId);
    void deleteByDeliveryIdAndIdNotIn(Long deliveryId, List<Long> keepIds);
}
