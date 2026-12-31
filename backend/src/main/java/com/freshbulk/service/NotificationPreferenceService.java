package com.freshbulk.service;

import com.freshbulk.dto.email.NotificationPreferenceDto;
import com.freshbulk.dto.email.UpdateNotificationPreferenceRequest;
import com.freshbulk.entity.NotificationPreference;
import com.freshbulk.entity.User;
import com.freshbulk.enums.SecurityEventStatus;
import com.freshbulk.enums.SecurityEventType;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.repository.NotificationPreferenceRepository;
import com.freshbulk.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages per-user email notification opt-ins while keeping transactional/security emails active.
 */
@Service
@RequiredArgsConstructor
public class NotificationPreferenceService {

    private final NotificationPreferenceRepository preferenceRepository;
    private final UserRepository userRepository;
    private final SecurityAuditService auditService;

    @Transactional
    public NotificationPreferenceDto getPreferences(Long userId) {
        NotificationPreference pref = preferenceRepository.findByUserId(userId)
                .orElseGet(() -> createDefaultPreference(userId));
        return toDto(pref);
    }

    @Transactional
    public NotificationPreferenceDto updatePreferences(
            Long userId,
            UpdateNotificationPreferenceRequest req,
            HttpServletRequest httpRequest
    ) {
        NotificationPreference pref = preferenceRepository.findByUserId(userId)
                .orElseGet(() -> createDefaultPreference(userId));

        if (req.getLoginAlertEnabled() != null) {
            pref.setLoginAlertEnabled(req.getLoginAlertEnabled());
        }
        if (req.getPromotionalEmailEnabled() != null) {
            pref.setPromotionalEmailEnabled(req.getPromotionalEmailEnabled());
        }
        if (req.getMarketPriceAlertEnabled() != null) {
            pref.setMarketPriceAlertEnabled(req.getMarketPriceAlertEnabled());
        }
        if (req.getProductAvailabilityAlertEnabled() != null) {
            pref.setProductAvailabilityAlertEnabled(req.getProductAvailabilityAlertEnabled());
        }

        pref = preferenceRepository.save(pref);
        auditService.recordEvent(
                pref.getUser(),
                SecurityEventType.NOTIFICATION_PREFERENCES_UPDATED,
                SecurityEventStatus.SUCCESS,
                httpRequest,
                "Updated email notification preferences"
        );
        return toDto(pref);
    }

    private NotificationPreference createDefaultPreference(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));
        NotificationPreference pref = new NotificationPreference();
        pref.setUser(user);
        pref.setLoginAlertEnabled(true);
        pref.setPromotionalEmailEnabled(false);
        pref.setMarketPriceAlertEnabled(false);
        pref.setProductAvailabilityAlertEnabled(false);
        return preferenceRepository.save(pref);
    }

    private NotificationPreferenceDto toDto(NotificationPreference pref) {
        NotificationPreferenceDto dto = new NotificationPreferenceDto();
        dto.setLoginAlertEnabled(pref.isLoginAlertEnabled());
        dto.setPromotionalEmailEnabled(pref.isPromotionalEmailEnabled());
        dto.setMarketPriceAlertEnabled(pref.isMarketPriceAlertEnabled());
        dto.setProductAvailabilityAlertEnabled(pref.isProductAvailabilityAlertEnabled());
        dto.setEssentialSecurityEmailsAlwaysEnabled(true);
        return dto;
    }
}
