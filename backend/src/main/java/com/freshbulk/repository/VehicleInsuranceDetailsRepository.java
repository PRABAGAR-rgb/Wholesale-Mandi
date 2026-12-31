package com.freshbulk.repository;

import com.freshbulk.entity.VehicleInsuranceDetails;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface VehicleInsuranceDetailsRepository extends JpaRepository<VehicleInsuranceDetails, Long> {
    Optional<VehicleInsuranceDetails> findByDeliveryPartnerId(Long deliveryPartnerId);
}
