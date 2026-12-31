package com.freshbulk.assistant.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Deterministic intent classifier for the read-only business intelligence assistant.
 * Blocks prompt injection attempts and maps questions strictly to allowlisted BI domains.
 */
@Service
@RequiredArgsConstructor
public class IntentRecognitionService {

    private static final Pattern SQL_OR_MUTATION_PATTERN = Pattern.compile(
            "\\b(select\\s+\\*|drop\\s+table|delete\\s+from|update\\s+\\w+\\s+set|insert\\s+into|truncate|alter\\s+table|exec\\b|union\\s+select)\\b",
            Pattern.CASE_INSENSITIVE
    );

    public enum AssistantIntent {
        SALES_SUMMARY,
        PROFIT_AND_LOSS,
        TOP_PRODUCTS,
        WASTAGE_ANALYSIS,
        INVENTORY_RISK,
        CUSTOMER_CREDIT_AND_RFM,
        SUPPLIER_PERFORMANCE,
        DELIVERY_AND_COD,
        DEMAND_FORECAST,
        REPLENISHMENT_QUEUE,
        SMART_ALERTS,
        UNKNOWN
    }

    public boolean isSuspiciousMutationOrSqlInjection(String question) {
        if (question == null) return false;
        return SQL_OR_MUTATION_PATTERN.matcher(question).find();
    }

    public AssistantIntent classify(String question) {
        if (question == null || question.isBlank()) {
            return AssistantIntent.UNKNOWN;
        }
        String q = question.toLowerCase(Locale.ROOT);
        if (q.contains("wastage") || q.contains("spoilage") || q.contains("spoil")) return AssistantIntent.WASTAGE_ANALYSIS;
        if (q.contains("expir") || q.contains("batch risk") || q.contains("low stock") || q.contains("out of stock")) return AssistantIntent.INVENTORY_RISK;
        if (q.contains("forecast") || q.contains("predict") || q.contains("demand")) return AssistantIntent.DEMAND_FORECAST;
        if (q.contains("replenish") || q.contains("reorder") || q.contains("restock")) return AssistantIntent.REPLENISHMENT_QUEUE;
        if (q.contains("profit") || q.contains("margin") || q.contains("expense") || q.contains("loss") || q.contains("p&l") || q.contains("gst")) return AssistantIntent.PROFIT_AND_LOSS;
        if (q.contains("supplier") || q.contains("vendor") || q.contains("farm") || q.contains("scorecard")) return AssistantIntent.SUPPLIER_PERFORMANCE;
        if (q.contains("customer") || q.contains("credit") || q.contains("receivable") || q.contains("rfm") || q.contains("overdue")) return AssistantIntent.CUSTOMER_CREDIT_AND_RFM;
        if (q.contains("delivery") || q.contains("cod") || q.contains("sla") || q.contains("partner")) return AssistantIntent.DELIVERY_AND_COD;
        if (q.contains("alert") || q.contains("anomal")) return AssistantIntent.SMART_ALERTS;
        if (q.contains("product") || q.contains("vegetable") || q.contains("tomato") || q.contains("onion") || q.contains("top selling")) return AssistantIntent.TOP_PRODUCTS;
        if (q.contains("sales") || q.contains("revenue") || q.contains("order") || q.contains("today") || q.contains("month")) return AssistantIntent.SALES_SUMMARY;
        return AssistantIntent.UNKNOWN;
    }
}
