package com.mediqueue.triage_service;

import com.mediqueue.triage_service.dto.request.AppointmentTriageRequest;
import com.mediqueue.triage_service.dto.request.CreateTriageRequest;
import com.mediqueue.triage_service.dto.request.UpdateTriageRequest;
import com.mediqueue.triage_service.dto.response.AiTriageAssessment;
import com.mediqueue.triage_service.dto.response.AppointmentTriageResponse;
import com.mediqueue.triage_service.dto.response.TriageResponse;
import com.mediqueue.triage_service.enums.Severity;
import com.mediqueue.triage_service.enums.TriageStatus;
import com.mediqueue.triage_service.exception.ResourceNotFoundException;
import com.mediqueue.triage_service.service.TriageService;
import com.mediqueue.triage_service.service.AiTriageService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Verifies that Triage Service starts with its test database and AI setup.
 */
@SpringBootTest
class TriageServiceApplicationTests {

	@Autowired
	private TriageService triageService;

	@MockitoBean
	private AiTriageService aiTriageService;

	@Test
	void contextLoads() {
	}

	@Test
	@Transactional
	void shouldCompleteTriageCrudLifecycle() {
		CreateTriageRequest createRequest = CreateTriageRequest.builder()
				.patientId("PAT-000001")
				.severity(Severity.CRITICAL)
				.symptoms("Chest pain")
				.department("Emergency")
				.build();

		TriageResponse created = triageService.createTriage(createRequest);

		assertThat(created.getTriageId()).matches("TRI-\\d{6}");
		assertThat(created.getStatus()).isEqualTo(TriageStatus.WAITING);
		assertThat(created.getPriorityScore()).isEqualTo(100);
		assertThat(created.getEstimatedWaitMinutes()).isEqualTo(5);
		assertThat(triageService.getTriageById(created.getTriageId()).getPatientId())
				.isEqualTo("PAT-000001");
		assertThat(triageService.getTriageByPatientId("PAT-000001").getTriageId())
				.isEqualTo(created.getTriageId());
		assertThat(triageService.getAllTriages()).hasSize(1);

		UpdateTriageRequest updateRequest = UpdateTriageRequest.builder()
				.severity(Severity.LOW)
				.status(TriageStatus.IN_PROGRESS)
				.symptoms("Stable")
				.department("General Medicine")
				.assignedDoctor("Dr. Rao")
				.build();

		TriageResponse updated = triageService.updateTriage(
				created.getTriageId(), updateRequest);

		assertThat(updated.getStatus()).isEqualTo(TriageStatus.IN_PROGRESS);
		assertThat(updated.getPriorityScore()).isEqualTo(25);
		assertThat(updated.getEstimatedWaitMinutes()).isEqualTo(60);

		triageService.deleteTriage(created.getTriageId());

		assertThatThrownBy(() -> triageService.getTriageById(created.getTriageId()))
				.isInstanceOf(ResourceNotFoundException.class);
	}

	@ParameterizedTest
	@CsvSource({
			"LOW, 25, 60",
			"MEDIUM, 50, 30",
			"HIGH, 75, 15",
			"CRITICAL, 100, 5"
	})
	@Transactional
	void shouldCalculatePriorityAndWaitTime(
			Severity severity,
			int expectedPriority,
			int expectedWaitMinutes) {

		CreateTriageRequest request = CreateTriageRequest.builder()
				.patientId("PAT-" + severity.name())
				.severity(severity)
				.symptoms("Test symptoms")
				.department("Emergency")
				.build();

		TriageResponse response = triageService.createTriage(request);

		assertThat(response.getStatus()).isEqualTo(TriageStatus.WAITING);
		assertThat(response.getPriorityScore()).isEqualTo(expectedPriority);
		assertThat(response.getEstimatedWaitMinutes()).isEqualTo(expectedWaitMinutes);
	}

	@Test
	@Transactional
	void shouldAssessAppointmentAndCalculateQueuePosition() {
		CreateTriageRequest existingRequest =
				CreateTriageRequest.builder()
						.patientId("PAT-CRITICAL-AHEAD")
						.severity(Severity.CRITICAL)
						.symptoms("Cardiac arrest")
						.department("Emergency")
						.build();
		triageService.createTriage(existingRequest);

		when(aiTriageService.assess(any()))
				.thenReturn(new AiTriageAssessment(
						"MEDIUM",
						25,
						"General Medicine"));

		AppointmentTriageRequest request =
				AppointmentTriageRequest.builder()
						.patientId("PAT-AI-001")
						.doctorId("DOC-001")
						.appointmentDate(LocalDate.now().plusDays(1))
						.appointmentTime(LocalTime.of(10, 0))
						.symptoms("Persistent fever and fatigue")
						.build();

		AppointmentTriageResponse response =
				triageService.assessAppointment(request);

		assertThat(response.getPriority()).isEqualTo("MEDIUM");
		assertThat(response.getEstimatedWaitTime()).isEqualTo(25);
		assertThat(response.getRecommendedDepartment())
				.isEqualTo("General Medicine");
		// Queue positions are department-scoped, so Emergency does not affect
		// this General Medicine assessment.
		assertThat(response.getQueuePosition()).isEqualTo(1);
		assertThat(triageService.getTriageByPatientId("PAT-AI-001")
				.getPriorityScore()).isEqualTo(50);
	}

}
