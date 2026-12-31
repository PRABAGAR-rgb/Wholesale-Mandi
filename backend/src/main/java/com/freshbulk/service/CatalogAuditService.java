package com.freshbulk.service;

import com.freshbulk.entity.CatalogAuditLog;
import com.freshbulk.entity.User;
import com.freshbulk.repository.CatalogAuditLogRepository;
import com.freshbulk.repository.UserRepository;
import com.freshbulk.util.ClientRequestUtils;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;

/**
 * Persists structured catalog and inventory audit trails with non-sensitive before/after snapshots.
 */
@Service
@RequiredArgsConstructor
public class CatalogAuditService {

    private final CatalogAuditLogRepository auditLogRepository;
    private final UserRepository userRepository;
    private final JsonMapper jsonMapper;

    @Transactional
    public void record(
            Long actorUserId,
            String actionType,
            String resourceType,
            Long resourceId,
            Map<String, Object> beforeValues,
            Map<String, Object> afterValues,
            String reason,
            HttpServletRequest request
    ) {
        User actor = actorUserId != null ? userRepository.findById(actorUserId).orElse(null) : null;
        CatalogAuditLog entry = new CatalogAuditLog();
        entry.setActorUser(actor);
        entry.setActionType(actionType);
        entry.setResourceType(resourceType);
        entry.setResourceId(resourceId);
        entry.setBeforeValues(beforeValues != null ? jsonMapper.writeValueAsString(beforeValues) : null);
        entry.setAfterValues(afterValues != null ? jsonMapper.writeValueAsString(afterValues) : null);
        entry.setReason(reason != null && reason.length() > 255 ? reason.substring(0, 255) : reason);
        entry.setIpAddress(request != null ? ClientRequestUtils.extractClientIp(request) : null);
        auditLogRepository.save(entry);
    }
}
