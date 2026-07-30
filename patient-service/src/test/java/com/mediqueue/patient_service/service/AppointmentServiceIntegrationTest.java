package com.mediqueue.patient_service.service;

import com.mediqueue.patient_service.client.TriageClient;
import com.mediqueue.patient_service.client.dto.TriageAssessmentResponse;
import com.mediqueue.patient_service.dto.request.CreateAppointmentRequest;
import com.mediqueue.patient_service.dto.request.UpdateAppointmentRequest;
import com.mediqueue.patient_service.dto.response.AppointmentResponse;
import com.mediqueue.patient_service.entity.Patient;
import com.mediqueue.patient_service.enums.AppointmentStatus;
import com.mediqueue.patient_service.enums.Gender;
import com.mediqueue.patient_service.exception.BusinessValidationException;
import com.mediqueue.patient_service.exception.DuplicateResourceException;
import com.mediqueue.patient_service.exception.ResourceNotFoundException;
import com.mediqueue.patient_service.repository.PatientRepository;
import com.mediqueue.patient_service.repository.AppointmentRepository;
import feign.RetryableException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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
 * Verifies appointment transaction behavior across persistence and the
 * mocked Triage Service boundary.
 */
@SpringBootTest
@Transactional
class AppointmentServiceIntegrationTest {

    @Autowired
    private AppointmentService appointmentService;

    @Autowired
    private PatientRepository patientRepository;

    @Autowired
    private AppointmentRepository appointmentRepository;

    @MockitoBean
    private TriageClient triageClient;

    private String patientId;

    @BeforeEach
    void setUp() {
        Patient patient = Patient.builder()
                .patientId("PAT-TEST-001")
                .firstName("Test")
                .lastName("Patient")
                .email("appointment-test@mediqueue.com")
                .phone("9999999999")
                .gender(Gender.OTHER)
                .dateOfBirth(LocalDate.of(1990, 1, 1))
                .build();

        patientId = patientRepository.save(patient).getPatientId();

        when(triageClient.assessAppointment(any()))
                .thenReturn(TriageAssessmentResponse.builder()
                        .priority("HIGH")
                        .estimatedWaitTime(15)
                        .recommendedDepartment("Emergency Medicine")
                        .queuePosition(2)
                        .build());
    }

    @Test
    void shouldCreateReadUpdateAndDeleteAppointment() {
        AppointmentResponse created = appointmentService
                .createAppointment(patientId, createRequest(
                        "DOC-001",
                        LocalDate.now().plusDays(1),
                        LocalTime.of(10, 0)));

        assertThat(created.getAppointmentId())
                .startsWith("APT-");
        assertThat(created.getAppointmentStatus())
                .isEqualTo(AppointmentStatus.SCHEDULED);
        assertThat(created.getVersion()).isNotNull();

        AppointmentResponse fetched = appointmentService
                .getAppointmentById(created.getAppointmentId());

        assertThat(fetched.getPatientId()).isEqualTo(patientId);

        UpdateAppointmentRequest update =
                UpdateAppointmentRequest.builder()
                        .doctorId("DOC-001")
                        .appointmentDate(LocalDate.now().plusDays(2))
                        .appointmentTime(LocalTime.of(11, 0))
                        .appointmentStatus(AppointmentStatus.CONFIRMED)
                        .build();

        AppointmentResponse updated = appointmentService
                .updateAppointment(created.getAppointmentId(), update);

        assertThat(updated.getAppointmentStatus())
                .isEqualTo(AppointmentStatus.CONFIRMED);
        assertThat(updated.getAppointmentTime())
                .isEqualTo(LocalTime.of(11, 0));
        assertThat(appointmentService
                .getAppointmentsByPatientId(patientId))
                .hasSize(1);

        appointmentService.deleteAppointment(
                created.getAppointmentId());

        assertThatThrownBy(() -> appointmentService
                .getAppointmentById(created.getAppointmentId()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void shouldRejectDuplicateDoctorSlot() {
        LocalDate date = LocalDate.now().plusDays(1);
        LocalTime time = LocalTime.of(9, 30);

        appointmentService.createAppointment(
                patientId,
                createRequest("DOC-002", date, time));

        assertThatThrownBy(() -> appointmentService.createAppointment(
                patientId, createRequest("DOC-002", date, time)))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void shouldRejectInvalidStatusTransition() {
        AppointmentResponse created = appointmentService
                .createAppointment(patientId, createRequest(
                        "DOC-003",
                        LocalDate.now().plusDays(1),
                        LocalTime.of(12, 0)));

        UpdateAppointmentRequest update =
                UpdateAppointmentRequest.builder()
                        .doctorId("DOC-003")
                        .appointmentDate(LocalDate.now().plusDays(1))
                        .appointmentTime(LocalTime.of(12, 0))
                        .appointmentStatus(AppointmentStatus.COMPLETED)
                        .build();

        assertThatThrownBy(() -> appointmentService
                .updateAppointment(created.getAppointmentId(), update))
                .isInstanceOf(BusinessValidationException.class);
    }

    @Test
    void shouldRejectUnknownPatient() {
        CreateAppointmentRequest request =
                CreateAppointmentRequest.builder()
                        .doctorId("DOC-004")
                        .appointmentDate(LocalDate.now().plusDays(1))
                        .appointmentTime(LocalTime.of(13, 0))
                        .symptoms("Persistent cough")
                        .build();

        assertThatThrownBy(() ->
                appointmentService.createAppointment(
                        "PAT-UNKNOWN",
                        request))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void shouldNotPersistAppointmentWhenTriageIsUnavailable() {
        when(triageClient.assessAppointment(any()))
                .thenThrow(new RetryableException(
                        503,
                        "Unavailable",
                        feign.Request.HttpMethod.POST,
                        null,
                        (java.util.Date) null,
                        feign.Request.create(
                                feign.Request.HttpMethod.POST,
                                "/internal/v1/triages/assessments",
                                java.util.Map.of(),
                                null,
                                java.nio.charset.StandardCharsets.UTF_8,
                                null)));

        long countBefore = appointmentRepository.count();

        assertThatThrownBy(() -> appointmentService
                .createAppointment(
                        patientId,
                        createRequest(
                                "DOC-005",
                                LocalDate.now().plusDays(1),
                                LocalTime.of(14, 0))))
                .isInstanceOf(
                        com.mediqueue.patient_service.exception
                                .TriageServiceException.class);

        assertThat(appointmentRepository.count())
                .isEqualTo(countBefore);
    }

    private CreateAppointmentRequest createRequest(
            String doctorId,
            LocalDate date,
            LocalTime time) {

        return CreateAppointmentRequest.builder()
                .doctorId(doctorId)
                .appointmentDate(date)
                .appointmentTime(time)
                .symptoms("Chest pain and shortness of breath")
                .build();
    }
}
