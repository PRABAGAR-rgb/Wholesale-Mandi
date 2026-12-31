package com.freshbulk.repository;

import com.freshbulk.entity.DeliveryPartnerProfile;
import com.freshbulk.enums.AvailabilityStatus;
import com.freshbulk.enums.VerificationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DeliveryPartnerProfileRepository extends JpaRepository<DeliveryPartnerProfile, Long> {

    @EntityGraph(attributePaths = {"user"})
    Optional<DeliveryPartnerProfile> findById(Long id);

    @EntityGraph(attributePaths = {"user"})
    Optional<DeliveryPartnerProfile> findByUserId(Long userId);

    List<DeliveryPartnerProfile> findByAvailabilityStatusAndVerificationStatus(
            AvailabilityStatus availabilityStatus,
            VerificationStatus verificationStatus
    );

    @EntityGraph(attributePaths = {"user"})
    Page<DeliveryPartnerProfile> findByVerificationStatus(VerificationStatus verificationStatus, Pageable pageable);

    @EntityGraph(attributePaths = {"user"})
    Page<DeliveryPartnerProfile> findAll(Pageable pageable);

    long countByVerificationStatus(VerificationStatus verificationStatus);

    long countByAvailabilityStatusAndVerificationStatusAndActiveTrue(
            AvailabilityStatus availabilityStatus,
            VerificationStatus verificationStatus
    );
}
