package com.freshbulk.dto.email;

import com.freshbulk.enums.EmailType;
import lombok.Builder;
import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
@Builder
public class EmailStatisticsDto {
    private long totalEmails;
    private long sentCount;
    private long pendingCount;
    private long processingCount;
    private long failedCount;
    private long expiredCount;
    private double smtpAcceptanceRatePercent;
    private Map<EmailType, Long> byType;
    private List<EmailLogDto> recentActivity;
    private String note;
}
