package com.mediqueue.notification_service.controller;

import com.mediqueue.notification_service.dto.request.CreateNotificationRequest;
import com.mediqueue.notification_service.dto.request.UpdateNotificationRequest;
import com.mediqueue.notification_service.dto.response.NotificationResponse;
import com.mediqueue.notification_service.service.NotificationService;
import com.mediqueue.notification_service.service.NotificationAuthorizationService;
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
    private final NotificationAuthorizationService authorizationService;

    /**
     * Records a validated notification with pending status.
     */
    @PostMapping
    public ResponseEntity<NotificationResponse> createNotification(
            @RequestHeader("X-User-Role") String roles,
            @Valid @RequestBody CreateNotificationRequest request) {

        authorizationService.requireAdmin(roles);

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
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader("X-User-Role") String roles,
            @PathVariable String notificationId) {
        NotificationResponse response = notificationService.getNotificationById(notificationId);
        authorizationService.requireReadAccess(userId, roles, response);
        return ResponseEntity.ok(response);
    }

    /**
     * Retrieves all notification records.
     */
    @GetMapping
    public ResponseEntity<List<NotificationResponse>> getAllNotifications(
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader("X-User-Role") String roles) {

        if (authorizationService.hasRole(roles, "PATIENT")) {
            return ResponseEntity.ok(
                    notificationService.getNotificationsByPatientId(userId));
        }
        authorizationService.requireAdmin(roles);

        return ResponseEntity.ok(
                notificationService.getAllNotifications()
        );
    }

    /**
     * Updates notification content and recorded delivery status.
     */
    @PutMapping("/{notificationId}")
    public ResponseEntity<NotificationResponse> updateNotification(
            @RequestHeader("X-User-Role") String roles,
            @PathVariable String notificationId,
            @Valid @RequestBody UpdateNotificationRequest request) {

        authorizationService.requireAdmin(roles);

        return ResponseEntity.ok(
                notificationService.updateNotification(notificationId, request)
        );
    }

    /**
     * Permanently removes a notification record.
     */
    @DeleteMapping("/{notificationId}")
    public ResponseEntity<Void> deleteNotification(
            @RequestHeader("X-User-Role") String roles,
            @PathVariable String notificationId) {

        authorizationService.requireAdmin(roles);

        notificationService.deleteNotification(notificationId);

        return ResponseEntity.noContent().build();
    }
}
