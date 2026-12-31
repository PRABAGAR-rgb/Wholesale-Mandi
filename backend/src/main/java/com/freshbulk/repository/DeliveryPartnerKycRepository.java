package com.freshbulk.repository;

import com.freshbulk.entity.DeliveryPartnerKyc;
import com.freshbulk.enums.KycStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DeliveryPartnerKycRepository extends JpaRepository<DeliveryPartnerKyc, Long> {

    @EntityGraph(attributePaths = {"deliveryPartner", "deliveryPartner.user", "verifiedBy"})
    Optional<DeliveryPartnerKyc> findByDeliveryPartnerId(Long deliveryPartnerId);

    long countByOverallStatus(KycStatus overallStatus);
}
