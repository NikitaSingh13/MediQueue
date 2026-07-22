package com.mediqueue.triage_service;

import com.mediqueue.triage_service.dto.request.CreateTriageRequest;
import com.mediqueue.triage_service.dto.request.UpdateTriageRequest;
import com.mediqueue.triage_service.dto.response.TriageResponse;
import com.mediqueue.triage_service.enums.Severity;
import com.mediqueue.triage_service.enums.TriageStatus;
import com.mediqueue.triage_service.exception.ResourceNotFoundException;
import com.mediqueue.triage_service.service.TriageService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class TriageServiceApplicationTests {

	@Autowired
	private TriageService triageService;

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

}
