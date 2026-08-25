package com.mediqueue.notification_service.service;

import com.mediqueue.notification_service.dto.request.CreateNotificationRequest;
import com.mediqueue.notification_service.dto.request.UpdateNotificationRequest;
import com.mediqueue.notification_service.dto.response.NotificationResponse;

import java.util.List;

/**
 * Defines CRUD use cases for notification records.
 * External message delivery is outside the current implementation.
 */
public interface NotificationService {

    /**
     * Records a new notification with an initial pending status.
     */
    NotificationResponse createNotification(CreateNotificationRequest request);

    /**
     * Retrieves a notification by business identifier.
     */
    NotificationResponse getNotificationById(String notificationId);

    /**
     * Retrieves all notification records.
     */
    List<NotificationResponse> getAllNotifications();

    List<NotificationResponse> getNotificationsByPatientId(String patientId);

    /**
     * Updates notification content and its recorded status.
     */
    NotificationResponse updateNotification(
            String notificationId,
            UpdateNotificationRequest request);

    /**
     * Permanently deletes a notification record.
     */
    void deleteNotification(String notificationId);
}
