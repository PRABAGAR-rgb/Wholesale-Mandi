package com.freshbulk.dto.admin;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class DashboardStatsDto {
    private long totalCustomers;
    private long totalSuppliers;
    private long pendingSupplierApprovals;
    private long totalDeliveryPartners;
    private long pendingDeliveryApprovals;
    private long activeUsers;
    private long suspendedUsers;
    private long totalAdmins;
    private long totalAuditLogs;
}
