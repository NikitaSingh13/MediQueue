package com.mediqueue.notification_service.controller;

import com.mediqueue.notification_service.dto.request.CreateNotificationRequest;
import com.mediqueue.notification_service.dto.response.NotificationResponse;
import com.mediqueue.notification_service.service.NotificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

/** Internal synchronous entrypoint used only by Patient Service through Eureka. */
@RestController
@RequestMapping("/internal/v1/notifications")
@RequiredArgsConstructor
public class InternalNotificationController {
    private final NotificationService notificationService;

    @PostMapping
    public ResponseEntity<NotificationResponse> create(
            @Valid @RequestBody CreateNotificationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(notificationService.createNotification(request));
    }
}
