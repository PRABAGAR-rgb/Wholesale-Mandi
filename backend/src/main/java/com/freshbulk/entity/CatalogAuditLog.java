package com.freshbulk.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "catalog_audit_logs")
public class CatalogAuditLog extends CreatedAtEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_user_id", foreignKey = @ForeignKey(name = "fk_catalog_audit_actor"))
    private User actorUser;

    @NotBlank
    @Size(max = 80)
    @Column(name = "action_type", nullable = false, length = 80)
    private String actionType;

    @NotBlank
    @Size(max = 60)
    @Column(name = "resource_type", nullable = false, length = 60)
    private String resourceType;

    @Column(name = "resource_id")
    private Long resourceId;

    @Column(name = "before_values", columnDefinition = "TEXT")
    private String beforeValues;

    @Column(name = "after_values", columnDefinition = "TEXT")
    private String afterValues;

    @Size(max = 255)
    @Column(name = "reason", length = 255)
    private String reason;

    @Size(max = 64)
    @Column(name = "ip_address", length = 64)
    private String ipAddress;
}
