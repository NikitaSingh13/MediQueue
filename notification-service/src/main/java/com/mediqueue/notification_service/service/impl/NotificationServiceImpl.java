package com.mediqueue.notification_service.service.impl;

import com.mediqueue.notification_service.dto.request.CreateNotificationRequest;
import com.mediqueue.notification_service.dto.request.UpdateNotificationRequest;
import com.mediqueue.notification_service.dto.response.NotificationResponse;
import com.mediqueue.notification_service.entity.Notification;
import com.mediqueue.notification_service.enums.NotificationStatus;
import com.mediqueue.notification_service.exception.ResourceNotFoundException;
import com.mediqueue.notification_service.mapper.NotificationMapper;
import com.mediqueue.notification_service.repository.NotificationRepository;
import com.mediqueue.notification_service.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class NotificationServiceImpl implements NotificationService {

    private final NotificationRepository notificationRepository;
    private final NotificationMapper notificationMapper;

    @Override
    public NotificationResponse createNotification(
            CreateNotificationRequest request) {

        log.info("Creating notification for patient {}", request.getPatientId());

        Notification notification = notificationMapper.toEntity(request);
        notification.setNotificationStatus(NotificationStatus.PENDING);

        notification = notificationRepository.save(notification);
        notification.setNotificationId(generateNotificationId(notification.getId()));
        notification = notificationRepository.save(notification);

        log.info("Notification created successfully with Notification ID {}",
                notification.getNotificationId());

        return notificationMapper.toResponse(notification);
    }

    @Override
    @Transactional(readOnly = true)
    public NotificationResponse getNotificationById(String notificationId) {

        log.info("Fetching notification {}", notificationId);

        return notificationMapper.toResponse(findNotification(notificationId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<NotificationResponse> getAllNotifications() {

        log.info("Fetching all notifications");

        return notificationRepository.findAll()
                .stream()
                .map(notificationMapper::toResponse)
                .toList();
    }

    @Override
    public NotificationResponse updateNotification(
            String notificationId,
            UpdateNotificationRequest request) {

        log.info("Updating notification {}", notificationId);

        Notification notification = findNotification(notificationId);
        notificationMapper.updateEntity(request, notification);
        notification = notificationRepository.save(notification);

        log.info("Notification {} updated successfully", notificationId);

        return notificationMapper.toResponse(notification);
    }

    @Override
    public void deleteNotification(String notificationId) {

        log.info("Deleting notification {}", notificationId);

        Notification notification = findNotification(notificationId);
        notificationRepository.delete(notification);

        log.info("Notification {} deleted successfully", notificationId);
    }

    private Notification findNotification(String notificationId) {
        return notificationRepository.findByNotificationId(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Notification not found: " + notificationId));
    }

    private String generateNotificationId(Long id) {
        return String.format("NOT-%06d", id);
    }
}
