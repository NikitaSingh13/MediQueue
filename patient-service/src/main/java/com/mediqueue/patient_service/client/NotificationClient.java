package com.mediqueue.patient_service.client;

import com.mediqueue.patient_service.client.dto.NotificationRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Declares the synchronous HTTP contract from Patient Service to
 * Notification Service.
 *
 * Interview Note: the Feign client reuses Notification Service's existing
 * creation API while Eureka resolves the service location.
 */
@FeignClient(name = "notification-service", path = "/internal/v1/notifications")
public interface NotificationClient {

    /**
     * Requests storage and delivery of an appointment notification.
     *
     * @param request notification content and recipient information
     */
    @PostMapping
    void createNotification(@RequestBody NotificationRequest request);
}
