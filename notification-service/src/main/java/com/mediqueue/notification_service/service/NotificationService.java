package com.mediqueue.notification_service.service;

import com.mediqueue.notification_service.dto.request.CreateNotificationRequest;
import com.mediqueue.notification_service.dto.request.UpdateNotificationRequest;
import com.mediqueue.notification_service.dto.response.NotificationResponse;

import java.util.List;

public interface NotificationService {

    NotificationResponse createNotification(CreateNotificationRequest request);

    NotificationResponse getNotificationById(String notificationId);

    List<NotificationResponse> getAllNotifications();

    NotificationResponse updateNotification(
            String notificationId,
            UpdateNotificationRequest request);

    void deleteNotification(String notificationId);
}
