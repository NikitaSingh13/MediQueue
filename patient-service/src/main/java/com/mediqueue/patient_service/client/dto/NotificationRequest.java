package com.mediqueue.patient_service.client.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Carries appointment notification data from Patient Service to
 * Notification Service without sharing service-internal DTO classes.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificationRequest {

    private String patientId;
    private String recipientEmail;
    private String subject;
    private String message;
    private String notificationType;
}
