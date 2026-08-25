package com.mediqueue.notification_service;

import com.mediqueue.notification_service.dto.request.CreateNotificationRequest;
import com.mediqueue.notification_service.dto.request.UpdateNotificationRequest;
import com.mediqueue.notification_service.dto.response.NotificationResponse;
import com.mediqueue.notification_service.enums.NotificationStatus;
import com.mediqueue.notification_service.enums.NotificationType;
import com.mediqueue.notification_service.exception.ResourceNotFoundException;
import com.mediqueue.notification_service.service.EmailService;
import com.mediqueue.notification_service.service.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * Verifies that Notification Service starts with its test database configuration.
 */
@SpringBootTest
class NotificationServiceApplicationTests {

	@Autowired
	private NotificationService notificationService;

	@MockitoBean
	private EmailService emailService;

	@BeforeEach
	void setUp() {
		when(emailService.sendEmail(
				anyString(), anyString(), anyString()))
				.thenReturn(true);
	}

	@Test
	void contextLoads() {
	}

	@Test
	@Transactional
	void shouldCompleteNotificationCrudLifecycle() {
		CreateNotificationRequest createRequest = CreateNotificationRequest.builder()
				.patientId("PAT-000001")
				.recipientEmail("patient@example.com")
				.subject("Appointment update")
				.message("Your appointment is confirmed.")
				.notificationType(NotificationType.EMAIL)
				.build();

		NotificationResponse created =
				notificationService.createNotification(createRequest);

		assertThat(created.getNotificationId()).matches("NOT-\\d{6}");
		assertThat(created.getNotificationStatus())
				.isEqualTo(NotificationStatus.SENT);
		assertThat(notificationService.getNotificationById(
				created.getNotificationId()).getPatientId())
				.isEqualTo("PAT-000001");
		assertThat(notificationService.getAllNotifications()).hasSize(1);

		UpdateNotificationRequest updateRequest =
				UpdateNotificationRequest.builder()
						.recipientEmail("patient@example.com")
						.subject("Appointment sent")
						.message("The notification was sent.")
						.notificationType(NotificationType.EMAIL)
						.notificationStatus(NotificationStatus.SENT)
						.build();

		NotificationResponse updated = notificationService.updateNotification(
				created.getNotificationId(), updateRequest);

		assertThat(updated.getNotificationStatus())
				.isEqualTo(NotificationStatus.SENT);
		assertThat(updated.getPatientId()).isEqualTo("PAT-000001");

		notificationService.deleteNotification(created.getNotificationId());

		assertThatThrownBy(() -> notificationService.getNotificationById(
				created.getNotificationId()))
				.isInstanceOf(ResourceNotFoundException.class);
	}

	@Test
	@Transactional
	void shouldStoreFailedStatusWhenEmailCannotBeSent() {
		when(emailService.sendEmail(
				anyString(), anyString(), anyString()))
				.thenReturn(false);

		NotificationResponse created = notificationService
				.createNotification(CreateNotificationRequest.builder()
						.patientId("PAT-000002")
						.recipientEmail("unavailable@example.com")
						.subject("Appointment Scheduled")
						.message("Your appointment is scheduled.")
						.notificationType(NotificationType.EMAIL)
						.build());

		assertThat(created.getNotificationId()).isNotBlank();
		assertThat(created.getNotificationStatus())
				.isEqualTo(NotificationStatus.FAILED);
		assertThat(notificationService.getNotificationById(
				created.getNotificationId()).getNotificationStatus())
				.isEqualTo(NotificationStatus.FAILED);
	}

}
