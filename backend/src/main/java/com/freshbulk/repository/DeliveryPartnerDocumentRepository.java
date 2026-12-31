package com.freshbulk.repository;

import com.freshbulk.entity.DeliveryPartnerDocument;
import com.freshbulk.enums.DocumentSide;
import com.freshbulk.enums.DocumentVerificationStatus;
import com.freshbulk.enums.KycDocumentType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface DeliveryPartnerDocumentRepository extends JpaRepository<DeliveryPartnerDocument, Long> {

    @EntityGraph(attributePaths = {"deliveryPartner", "deliveryPartner.user", "reviewedBy"})
    Optional<DeliveryPartnerDocument> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"reviewedBy"})
    List<DeliveryPartnerDocument> findByDeliveryPartnerIdAndActiveVersionTrueOrderByDocumentTypeAscDocumentSideAsc(
            Long deliveryPartnerId
    );

    List<DeliveryPartnerDocument> findByDeliveryPartnerIdOrderByCreatedAtDesc(Long deliveryPartnerId);

    Optional<DeliveryPartnerDocument> findByDeliveryPartnerIdAndDocumentTypeAndDocumentSideAndActiveVersionTrue(
            Long deliveryPartnerId,
            KycDocumentType documentType,
            DocumentSide documentSide
    );

    @Query("""
        SELECT d FROM DeliveryPartnerDocument d
        JOIN FETCH d.deliveryPartner dp
        JOIN FETCH dp.user u
        WHERE d.activeVersion = true
          AND d.expiryDate IS NOT NULL
          AND d.verificationStatus IN :statuses
          AND d.expiryDate <= :cutoffDate
        ORDER BY d.expiryDate ASC
        """)
    List<DeliveryPartnerDocument> findExpiringOrExpiredDocuments(
            @Param("statuses") Collection<DocumentVerificationStatus> statuses,
            @Param("cutoffDate") LocalDate cutoffDate
    );

    @Query("""
        SELECT d FROM DeliveryPartnerDocument d
        WHERE d.activeVersion = false
          AND d.retentionExpiresAt IS NOT NULL
          AND d.retentionExpiresAt <= :now
        """)
    List<DeliveryPartnerDocument> findRetentionExpiredInactiveDocuments(@Param("now") Instant now);
}
