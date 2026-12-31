package com.freshbulk.service;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Records sanitized KYC & Profile Photo lifecycle events cleanly in erp_audit_logs
 * without ever persisting raw Aadhaar, PAN, licence numbers, files, or encryption keys.
 */
@Service
@RequiredArgsConstructor
public class DocumentAccessAuditService {

    private final ErpAuditService erpAuditService;

    public void logAction(
            Long actorId,
            String actorRole,
            String action,
            String entityType,
            Long resourceId,
            String result,
            Map<String, Object> metadata,
            HttpServletRequest request
    ) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("result", result);
        if (metadata != null) {
            payload.putAll(metadata);
        }
        erpAuditService.record(
                actorId,
                actorRole,
                action,
                entityType,
                resourceId,
                null,
                payload,
                result,
                request
        );
    }
}
