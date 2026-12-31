package com.freshbulk.entity;

import com.freshbulk.enums.CustomerReturnStatus;
import com.freshbulk.enums.ReturnReason;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
        name = "customer_returns",
        uniqueConstraints = @UniqueConstraint(name = "uk_customer_returns_number", columnNames = "return_number")
)
public class CustomerReturn extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Size(max = 50)
    @Column(name = "return_number", nullable = false, length = 50)
    private String returnNumber;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false, foreignKey = @ForeignKey(name = "fk_cr_order"))
    private Order order;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false, foreignKey = @ForeignKey(name = "fk_cr_customer"))
    private User customer;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private CustomerReturnStatus status = CustomerReturnStatus.REQUESTED;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "reason", nullable = false, length = 40)
    private ReturnReason reason;

    @Size(max = 1000)
    @Column(name = "customer_notes", length = 1000)
    private String customerNotes;

    @Size(max = 1000)
    @Column(name = "admin_notes", length = 1000)
    private String adminNotes;

    @Size(max = 500)
    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @Size(max = 500)
    @Column(name = "supporting_image_url", length = 500)
    private String supportingImageUrl;

    @NotNull
    @DecimalMin("0.00")
    @Column(name = "total_refund_credit", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalRefundCredit = BigDecimal.ZERO;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "inspected_by", foreignKey = @ForeignKey(name = "fk_cr_inspector"))
    private User inspectedBy;

    @Column(name = "inspected_at")
    private Instant inspectedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approved_by", foreignKey = @ForeignKey(name = "fk_cr_approver"))
    private User approvedBy;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @OneToMany(mappedBy = "customerReturn", fetch = FetchType.LAZY)
    private List<CustomerReturnItem> items = new ArrayList<>();
}
