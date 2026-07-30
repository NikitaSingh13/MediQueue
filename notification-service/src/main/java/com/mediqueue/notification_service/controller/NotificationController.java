package com.mediqueue.notification_service.controller;

import com.mediqueue.notification_service.dto.request.CreateNotificationRequest;
import com.mediqueue.notification_service.dto.request.UpdateNotificationRequest;
import com.mediqueue.notification_service.dto.response.NotificationResponse;
import com.mediqueue.notification_service.service.NotificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Exposes CRUD operations for notification records as JSON REST endpoints.
 * These endpoints store notification state but do not deliver messages.
 */
@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    /**
     * Records a validated notification with pending status.
     */
    @PostMapping
    public ResponseEntity<NotificationResponse> createNotification(
            @Valid @RequestBody CreateNotificationRequest request) {

        NotificationResponse response =
                notificationService.createNotification(request);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(response);
    }

    /**
     * Retrieves a notification by its business identifier.
     */
    @GetMapping("/{notificationId}")
    public ResponseEntity<NotificationResponse> getNotificationById(
            @PathVariable String notificationId) {

        return ResponseEntity.ok(
                notificationService.getNotificationById(notificationId)
        );
    }

    /**
     * Retrieves all notification records.
     */
    @GetMapping
    public ResponseEntity<List<NotificationResponse>> getAllNotifications() {

        return ResponseEntity.ok(
                notificationService.getAllNotifications()
        );
    }

    /**
     * Updates notification content and recorded delivery status.
     */
    @PutMapping("/{notificationId}")
    public ResponseEntity<NotificationResponse> updateNotification(
            @PathVariable String notificationId,
            @Valid @RequestBody UpdateNotificationRequest request) {

        return ResponseEntity.ok(
                notificationService.updateNotification(notificationId, request)
        );
    }

    /**
     * Permanently removes a notification record.
     */
    @DeleteMapping("/{notificationId}")
    public ResponseEntity<Void> deleteNotification(
            @PathVariable String notificationId) {

        notificationService.deleteNotification(notificationId);

        return ResponseEntity.noContent().build();
    }
}
