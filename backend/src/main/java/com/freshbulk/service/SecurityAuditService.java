package com.freshbulk.service;

import com.freshbulk.entity.SecurityAuditLog;
import com.freshbulk.entity.User;
import com.freshbulk.enums.SecurityEventStatus;
import com.freshbulk.enums.SecurityEventType;
import com.freshbulk.repository.SecurityAuditLogRepository;
import com.freshbulk.util.ClientRequestUtils;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Persists security audit logs.
 *
 * <p>{@link #recordEvent} participates in the active transaction so newly created users are visible
 * to foreign keys. {@link #recordEventInNewTransaction} runs in {@code REQUIRES_NEW} for failure/blocked
 * events on existing users where the outer transaction rolls back or throws.
 */
@Service
@RequiredArgsConstructor
public class SecurityAuditService {

    private final SecurityAuditLogRepository auditLogRepository;

    @Transactional
    public void recordEvent(
            User user,
            SecurityEventType eventType,
            SecurityEventStatus eventStatus,
            HttpServletRequest request,
            String description
    ) {
        persistLog(user, eventType, eventStatus, request, description);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordEventInNewTransaction(
            User user,
            SecurityEventType eventType,
            SecurityEventStatus eventStatus,
            HttpServletRequest request,
            String description
    ) {
        persistLog(user, eventType, eventStatus, request, description);
    }

    private void persistLog(
            User user,
            SecurityEventType eventType,
            SecurityEventStatus eventStatus,
            HttpServletRequest request,
            String description
    ) {
        SecurityAuditLog log = new SecurityAuditLog();
        log.setUser(user);
        log.setEventType(eventType);
        log.setEventStatus(eventStatus);
        log.setIpAddress(ClientRequestUtils.extractClientIp(request));
        log.setUserAgent(ClientRequestUtils.extractUserAgent(request));
        log.setDescription(description != null && description.length() > 500
                ? description.substring(0, 500) : description);
        auditLogRepository.save(log);
    }
}
