package com.freshbulk.entity;

import com.freshbulk.enums.DocumentSide;
import com.freshbulk.enums.DocumentVerificationStatus;
import com.freshbulk.enums.KycDocumentType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "delivery_partner_documents")
public class DeliveryPartnerDocument extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "delivery_partner_id", nullable = false, foreignKey = @ForeignKey(name = "fk_dp_docs_partner"))
    private DeliveryPartnerProfile deliveryPartner;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "document_type", nullable = false, length = 40)
    private KycDocumentType documentType;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "document_side", nullable = false, length = 20)
    private DocumentSide documentSide = DocumentSide.SINGLE;

    @Size(max = 64)
    @Column(name = "masked_document_number", length = 64)
    private String maskedDocumentNumber;

    @Column(name = "encrypted_document_number", columnDefinition = "TEXT")
    private String encryptedDocumentNumber;

    @Size(max = 150)
    @Column(name = "document_holder_name", length = 150)
    private String documentHolderName;

    @NotBlank
    @Size(max = 255)
    @Column(name = "storage_key", nullable = false, length = 255)
    private String storageKey;

    @Size(max = 150)
    @Column(name = "original_filename_sanitized", length = 150)
    private String originalFilenameSanitized;

    @NotBlank
    @Size(max = 80)
    @Column(name = "content_type", nullable = false, length = 80)
    private String contentType;

    @Column(name = "file_size", nullable = false)
    private long fileSize;

    @NotBlank
    @Size(max = 64)
    @Column(name = "file_checksum", nullable = false, length = 64)
    private String fileChecksum;

    @Column(name = "issue_date")
    private LocalDate issueDate;

    @Column(name = "expiry_date")
    private LocalDate expiryDate;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", nullable = false, length = 35)
    private DocumentVerificationStatus verificationStatus = DocumentVerificationStatus.DRAFT;

    @Size(max = 500)
    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @Size(max = 500)
    @Column(name = "reviewer_notes", length = 500)
    private String reviewerNotes;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by", foreignKey = @ForeignKey(name = "fk_dp_docs_reviewer"))
    private User reviewedBy;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(name = "submitted_at")
    private Instant submittedAt;

    @Column(name = "replaced_by_document_id")
    private Long replacedByDocumentId;

    @Column(name = "superseded_at")
    private Instant supersededAt;

    @Column(name = "retention_expires_at")
    private Instant retentionExpiresAt;

    @Column(name = "is_active_version", nullable = false)
    private boolean activeVersion = true;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;
}
