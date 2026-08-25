package com.mediqueue.patient_service.service;

import com.mediqueue.patient_service.client.NotificationClient;
import com.mediqueue.patient_service.client.TriageClient;
import com.mediqueue.patient_service.client.dto.TriageAssessmentRequest;
import com.mediqueue.patient_service.client.dto.TriageAssessmentResponse;
import com.mediqueue.patient_service.dto.request.CreateAppointmentRequest;
import com.mediqueue.patient_service.dto.response.AppointmentResponse;
import com.mediqueue.patient_service.entity.Doctor;
import com.mediqueue.patient_service.entity.Patient;
import com.mediqueue.patient_service.enums.Gender;
import com.mediqueue.patient_service.exception.BusinessValidationException;
import com.mediqueue.patient_service.exception.DuplicateResourceException;
import com.mediqueue.patient_service.repository.DoctorRepository;
import com.mediqueue.patient_service.repository.PatientRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@SpringBootTest
@Transactional
class DoctorAllocationIntegrationTest {
    @Autowired private AppointmentService appointmentService;
    @Autowired private PatientRepository patientRepository;
    @Autowired private DoctorRepository doctorRepository;
    @MockitoBean private TriageClient triageClient;
    @MockitoBean private NotificationClient notificationClient;

    @BeforeEach
    void setUp() {
        patient("PAT-ALLOC-1", "alloc1@mediqueue.test", "9111111111");
        patient("PAT-ALLOC-2", "alloc2@mediqueue.test", "9222222222");
        doctor("DOC-100", "Emergency Medicine", true);
        doctor("DOC-200", "Emergency Medicine", true);
        doctor("DOC-300", "Cardiology", true);
        doctor("DOC-400", "Emergency Medicine", false);
        when(triageClient.assessAppointment(any())).thenReturn(
                TriageAssessmentResponse.builder().priority("HIGH")
                        .estimatedWaitTime(15)
                        .recommendedDepartment("Emergency Medicine")
                        .queuePosition(1).build());
    }

    @Test
    void allocatesLowestAvailableDoctorAndUsesAiDepartment() {
        AppointmentResponse response = appointmentService.createAppointment(
                "PAT-ALLOC-1", request(null, LocalTime.of(9, 0)));
        assertThat(response.getDoctorId()).isEqualTo("DOC-100");
        assertThat(response.getRecommendedDepartment()).isEqualTo("Emergency Medicine");
        verify(triageClient).assessAppointment(argThat(request ->
                request.getPatientId().equals("PAT-ALLOC-1")));
        verify(triageClient).assignDoctor(eq("PAT-ALLOC-1"),
                argThat(request -> request.getDoctorId().equals("DOC-100")));
    }

    @Test
    void rejectsInactiveAndWrongDepartmentRequestedDoctors() {
        assertThatThrownBy(() -> appointmentService.createAppointment(
                "PAT-ALLOC-1", request("DOC-400", LocalTime.of(10, 0))))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("inactive");
        assertThatThrownBy(() -> appointmentService.createAppointment(
                "PAT-ALLOC-2", request("DOC-300", LocalTime.of(11, 0))))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("department");
    }

    @Test
    void bookedRequestedDoctorIsRejectedAndAutoAllocationUsesNextDoctor() {
        LocalTime time = LocalTime.of(12, 0);
        appointmentService.createAppointment("PAT-ALLOC-1", request("DOC-100", time));
        assertThatThrownBy(() -> appointmentService.createAppointment(
                "PAT-ALLOC-2", request("DOC-100", time)))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("already booked");

        AppointmentResponse allocated = appointmentService.createAppointment(
                "PAT-ALLOC-2", request(null, time));
        assertThat(allocated.getDoctorId()).isEqualTo("DOC-200");
    }

    private CreateAppointmentRequest request(String doctorId, LocalTime time) {
        return CreateAppointmentRequest.builder().doctorId(doctorId)
                .appointmentDate(LocalDate.now().plusDays(5))
                .appointmentTime(time).symptoms("Severe chest pain").build();
    }

    private void doctor(String id, String department, boolean active) {
        doctorRepository.save(Doctor.builder().doctorId(id).name("Doctor " + id)
                .email(id.toLowerCase() + "@mediqueue.test")
                .department(department).active(active).build());
    }

    private void patient(String id, String email, String phone) {
        patientRepository.save(Patient.builder().patientId(id).firstName("Test")
                .lastName("Patient").email(email).phone(phone).gender(Gender.OTHER)
                .dateOfBirth(LocalDate.of(1990, 1, 1)).build());
    }
}
