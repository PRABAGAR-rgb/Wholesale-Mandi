package com.freshbulk.service;

import com.freshbulk.entity.ErpAuditLog;
import com.freshbulk.entity.User;
import com.freshbulk.repository.ErpAuditLogRepository;
import com.freshbulk.repository.UserRepository;
import com.freshbulk.util.ClientRequestUtils;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

@Service
@RequiredArgsConstructor
public class ErpAuditService {

    private final ErpAuditLogRepository erpAuditLogRepository;
    private final UserRepository userRepository;
    private final JsonMapper jsonMapper;

    @Transactional
    public void record(
            Long actorUserId,
            String actorRole,
            String action,
            String resourceType,
            Long resourceId,
            Object previousValue,
            Object newValue,
            String reason,
            HttpServletRequest request
    ) {
        User actor = actorUserId != null ? userRepository.findById(actorUserId).orElse(null) : null;
        ErpAuditLog logEntry = new ErpAuditLog();
        logEntry.setActorUser(actor);
        logEntry.setActorRole(actorRole);
        logEntry.setAction(action);
        logEntry.setResourceType(resourceType);
        logEntry.setResourceId(resourceId);
        logEntry.setPreviousValue(serializeSafely(previousValue));
        logEntry.setNewValue(serializeSafely(newValue));
        logEntry.setReason(reason != null && reason.length() > 500 ? reason.substring(0, 500) : reason);
        logEntry.setIpAddress(request != null ? ClientRequestUtils.extractClientIp(request) : null);
        erpAuditLogRepository.save(logEntry);
    }

    private String serializeSafely(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof String str) {
            return str;
        }
        try {
            return jsonMapper.writeValueAsString(value);
        } catch (Exception ex) {
            return String.valueOf(value);
        }
    }
}
