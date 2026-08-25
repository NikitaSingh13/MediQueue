package com.mediqueue.notification_service.service.impl;

import com.mediqueue.notification_service.dto.request.CreateNotificationRequest;
import com.mediqueue.notification_service.dto.request.UpdateNotificationRequest;
import com.mediqueue.notification_service.dto.response.NotificationResponse;
import com.mediqueue.notification_service.entity.Notification;
import com.mediqueue.notification_service.enums.NotificationStatus;
import com.mediqueue.notification_service.enums.NotificationType;
import com.mediqueue.notification_service.exception.ResourceNotFoundException;
import com.mediqueue.notification_service.mapper.NotificationMapper;
import com.mediqueue.notification_service.repository.NotificationRepository;
import com.mediqueue.notification_service.service.NotificationService;
import com.mediqueue.notification_service.service.EmailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Implements transactional CRUD and best-effort email delivery for notification
 * records. Persistence happens before delivery is attempted.
 */
@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class NotificationServiceImpl implements NotificationService {

    /** Performs database operations for notification entities. */
    private final NotificationRepository notificationRepository;
    /** Separates public DTOs from persistence entities. */
    private final NotificationMapper notificationMapper;
    /** Isolates SMTP delivery so mail failures remain non-fatal. */
    private final EmailService emailService;

    /**
     * Records a notification with pending status and a generated business ID.
     */
    @Override
    public NotificationResponse createNotification(
            CreateNotificationRequest request) {

        log.info("Creating notification for patient {}", request.getPatientId());

        Notification notification = notificationMapper.toEntity(request);
        notification.setNotificationStatus(NotificationStatus.PENDING);

        notification = notificationRepository.save(notification);
        notification.setNotificationId(generateNotificationId(notification.getId()));
        notification = notificationRepository.saveAndFlush(notification);

        if (notification.getNotificationType() == NotificationType.EMAIL) {
            boolean sent = emailService.sendEmail(
                    notification.getRecipientEmail(),
                    notification.getSubject(),
                    notification.getMessage());

            notification.setNotificationStatus(sent
                    ? NotificationStatus.SENT
                    : NotificationStatus.FAILED);
            notification = notificationRepository.save(notification);
        }

        log.info("Notification created successfully with Notification ID {}",
                notification.getNotificationId());

        return notificationMapper.toResponse(notification);
    }

    /**
     * Retrieves one notification in a read-only transaction.
     */
    @Override
    @Transactional(readOnly = true)
    public NotificationResponse getNotificationById(String notificationId) {

        log.info("Fetching notification {}", notificationId);

        return notificationMapper.toResponse(findNotification(notificationId));
    }

    /**
     * Retrieves every notification in a read-only transaction.
     */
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
    @Transactional(readOnly = true)
    public List<NotificationResponse> getNotificationsByPatientId(String patientId) {
        return notificationRepository.findAllByPatientIdOrderByCreatedAtDesc(patientId)
                .stream().map(notificationMapper::toResponse).toList();
    }

    /**
     * Updates the content, channel, and recorded status of a notification.
     */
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

    /**
     * Permanently removes an existing notification record.
     */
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
