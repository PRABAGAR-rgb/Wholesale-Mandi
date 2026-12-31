package com.freshbulk.entity;

import com.freshbulk.enums.DocumentVerificationStatus;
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
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "document_verification_history")
public class DocumentVerificationHistory extends CreatedAtEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "document_id", foreignKey = @ForeignKey(name = "fk_doc_hist_document"))
    private DeliveryPartnerDocument document;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "delivery_partner_id", nullable = false, foreignKey = @ForeignKey(name = "fk_doc_hist_partner"))
    private DeliveryPartnerProfile deliveryPartner;

    @NotBlank
    @Size(max = 40)
    @Column(name = "action_type", nullable = false, length = 40)
    private String actionType;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_status", length = 35)
    private DocumentVerificationStatus previousStatus;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", nullable = false, length = 35)
    private DocumentVerificationStatus newStatus;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewer_id", foreignKey = @ForeignKey(name = "fk_doc_hist_reviewer"))
    private User reviewer;

    @Size(max = 150)
    @Column(name = "reviewer_name_snapshot", length = 150)
    private String reviewerNameSnapshot;

    @Size(max = 500)
    @Column(name = "review_reason", length = 500)
    private String reviewReason;

    @Size(max = 500)
    @Column(name = "review_notes", length = 500)
    private String reviewNotes;
}
