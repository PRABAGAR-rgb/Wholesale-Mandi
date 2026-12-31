package com.freshbulk.entity;

import com.freshbulk.enums.ReportFormat;
import com.freshbulk.enums.ReportType;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "report_templates")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReportTemplate extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "template_code", nullable = false, unique = true, length = 64)
    private String templateCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "report_type", nullable = false, length = 60)
    private ReportType reportType;

    @Column(name = "display_name", nullable = false, length = 150)
    private String displayName;

    @Column(name = "description", length = 500)
    private String description;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "default_format", nullable = false, length = 20)
    private ReportFormat defaultFormat = ReportFormat.PDF;

    @Builder.Default
    @Column(name = "supports_csv", nullable = false)
    private boolean supportsCsv = true;

    @Builder.Default
    @Column(name = "supports_excel", nullable = false)
    private boolean supportsExcel = true;

    @Builder.Default
    @Column(name = "supports_pdf", nullable = false)
    private boolean supportsPdf = true;

    @Column(name = "required_permission", nullable = false, length = 80)
    private String requiredPermission;

    @Builder.Default
    @Column(name = "active", nullable = false)
    private boolean active = true;
}
