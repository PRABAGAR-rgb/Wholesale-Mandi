package com.freshbulk.assistant.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class AssistantDtos {

    private AssistantDtos() {
    }

    @Data
    public static class AssistantQueryRequest {
        @NotBlank
        @Size(max = 600)
        private String question;
        private LocalDate fromDate;
        private LocalDate toDate;
    }

    @Data
    @Builder
    public static class AssistantResponseDto {
        private String recognizedIntent;
        private String answerSummary;
        private String dataSource;
        private LocalDate fromDate;
        private LocalDate toDate;
        private Map<String, Object> keyMetrics;
        private List<Map<String, Object>> tableRows;
        private String disclaimer;
        private boolean readOnlyVerified;
    }
}
