package com.mediqueue.notification_service.dto.response;

import com.mediqueue.notification_service.enums.NotificationStatus;
import com.mediqueue.notification_service.enums.NotificationType;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Exposes notification data without returning the JPA entity directly.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificationResponse {

    private String notificationId;
    private String patientId;
    private String recipientEmail;
    private String subject;
    private String message;
    private NotificationType notificationType;
    private NotificationStatus notificationStatus;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
