package com.freshbulk.repository;

import com.freshbulk.entity.DrivingLicenceDetails;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DrivingLicenceDetailsRepository extends JpaRepository<DrivingLicenceDetails, Long> {
    Optional<DrivingLicenceDetails> findByDeliveryPartnerId(Long deliveryPartnerId);
}
