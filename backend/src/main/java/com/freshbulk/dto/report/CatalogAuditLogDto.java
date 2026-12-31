package com.freshbulk.dto.report;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CatalogAuditLogDto {

    private Long id;
    private String actorName;
    private String actorEmail;
    private String actionType;
    private String resourceType;
    private Long resourceId;
    private String beforeValues;
    private String afterValues;
    private String reason;
    private Instant createdAt;
}
