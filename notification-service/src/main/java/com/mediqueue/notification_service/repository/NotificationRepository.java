package com.mediqueue.notification_service.repository;

import com.mediqueue.notification_service.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.List;

/**
 * Provides Spring Data JPA persistence for notification records.
 */
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    /**
     * Finds a notification by its public business identifier.
     */
    Optional<Notification> findByNotificationId(String notificationId);

    List<Notification> findAllByPatientIdOrderByCreatedAtDesc(String patientId);
}
