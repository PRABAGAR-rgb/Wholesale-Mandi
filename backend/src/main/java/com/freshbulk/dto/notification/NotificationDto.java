package com.freshbulk.dto.notification;

import com.freshbulk.enums.NotificationType;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class NotificationDto {
    private Long id;
    private String title;
    private String message;
    private NotificationType notificationType;
    private String referenceType;
    private Long referenceId;
    private boolean isRead;
    private Instant readAt;
    private Instant createdAt;
}
