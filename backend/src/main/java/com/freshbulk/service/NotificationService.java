package com.freshbulk.service;

import com.freshbulk.dto.notification.NotificationDto;
import com.freshbulk.entity.Notification;
import com.freshbulk.entity.User;
import com.freshbulk.entity.UserRole;
import com.freshbulk.enums.AccountStatus;
import com.freshbulk.enums.NotificationType;
import com.freshbulk.enums.RoleName;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.mapper.DtoMapper;
import com.freshbulk.repository.NotificationRepository;
import com.freshbulk.repository.UserRoleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRoleRepository userRoleRepository;

    @Transactional
    public void notifyUser(
            User user,
            String title,
            String message,
            NotificationType type,
            String referenceType,
            Long referenceId
    ) {
        Notification notification = new Notification();
        notification.setUser(user);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setNotificationType(type);
        notification.setReferenceType(referenceType);
        notification.setReferenceId(referenceId);
        notification.setRead(false);
        notificationRepository.save(notification);
    }

    @Transactional
    public void notifyAdmins(
            String title,
            String message,
            NotificationType type,
            String referenceType,
            Long referenceId
    ) {
        Set<Long> notifiedUserIds = new HashSet<>();
        for (RoleName roleName : Set.of(RoleName.ADMIN, RoleName.SUPER_ADMIN)) {
            Page<UserRole> adminRoles = userRoleRepository.findByRoleNameWithUser(roleName, Pageable.unpaged());
            for (UserRole ur : adminRoles) {
                User admin = ur.getUser();
                if (admin.getAccountStatus() == AccountStatus.ACTIVE && notifiedUserIds.add(admin.getId())) {
                    notifyUser(admin, title, message, type, referenceType, referenceId);
                }
            }
        }
    }

    @Transactional(readOnly = true)
    public Page<NotificationDto> getUserNotifications(Long userId, Pageable pageable) {
        return notificationRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable)
                .map(DtoMapper::toNotificationDto);
    }

    @Transactional(readOnly = true)
    public long getUnreadCount(Long userId) {
        return notificationRepository.countByUserIdAndIsReadFalse(userId);
    }

    @Transactional
    public NotificationDto markAsRead(Long notificationId, Long userId) {
        Notification notification = notificationRepository.findByIdAndUserId(notificationId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found"));
        if (!notification.isRead()) {
            notification.setRead(true);
            notification.setReadAt(Instant.now());
            notification = notificationRepository.save(notification);
        }
        return DtoMapper.toNotificationDto(notification);
    }

    @Transactional
    public int markAllAsRead(Long userId) {
        return notificationRepository.markAllAsRead(userId, Instant.now());
    }
}
