package com.mediqueue.notification_service;

import com.mediqueue.notification_service.dto.response.NotificationResponse;
import com.mediqueue.notification_service.enums.NotificationStatus;
import com.mediqueue.notification_service.enums.NotificationType;
import com.mediqueue.notification_service.service.NotificationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class NotificationAuthorizationIntegrationTest {
    @Autowired private MockMvc mockMvc;
    @MockitoBean private NotificationService notificationService;

    @Test
    void patientReadsOwnNotificationsButCannotReadOrModifyAnotherPatients()
            throws Exception {
        when(notificationService.getNotificationsByPatientId("PAT-1"))
                .thenReturn(List.of(notification("PAT-1")));
        when(notificationService.getNotificationById("NOT-OTHER"))
                .thenReturn(notification("PAT-2"));

        mockMvc.perform(get("/api/v1/notifications")
                        .header("X-User-Id", "PAT-1")
                        .header("X-User-Role", "PATIENT"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/notifications/NOT-OTHER")
                        .header("X-User-Id", "PAT-1")
                        .header("X-User-Role", "PATIENT"))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/notifications/NOT-OTHER")
                        .header("X-User-Id", "PAT-1")
                        .header("X-User-Role", "PATIENT"))
                .andExpect(status().isForbidden());
        verify(notificationService, never()).deleteNotification(anyString());
    }

    @Test
    void adminCanManageNotificationsAndDoctorCannotListThem() throws Exception {
        when(notificationService.getAllNotifications()).thenReturn(List.of());
        mockMvc.perform(get("/api/v1/notifications")
                        .header("X-User-Id", "ADMIN-1")
                        .header("X-User-Role", "ADMIN"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/notifications")
                        .header("X-User-Id", "DOC-1")
                        .header("X-User-Role", "DOCTOR"))
                .andExpect(status().isForbidden());
    }

    private NotificationResponse notification(String patientId) {
        return NotificationResponse.builder().notificationId("NOT-OTHER")
                .patientId(patientId).recipientEmail("patient@example.com")
                .subject("Appointment Scheduled").message("Scheduled")
                .notificationType(NotificationType.EMAIL)
                .notificationStatus(NotificationStatus.SENT).build();
    }
}
