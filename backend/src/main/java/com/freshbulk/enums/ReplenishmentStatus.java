package com.freshbulk.enums;

/**
 * Approval workflow states for smart replenishment recommendations.
 */
public enum ReplenishmentStatus {
    PENDING_REVIEW,
    APPROVED,
    CONVERTED_TO_DRAFT_PO,
    REJECTED,
    EXPIRED
}
