package com.mediqueue.patient_service.controller;

import com.mediqueue.patient_service.dto.request.UpdateAppointmentRequest;
import com.mediqueue.patient_service.dto.response.AppointmentResponse;
import com.mediqueue.patient_service.enums.AppointmentStatus;
import com.mediqueue.patient_service.exception.AppointmentConflictException;
import com.mediqueue.patient_service.service.AppointmentService;
import com.mediqueue.patient_service.service.PatientService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Exercises role and ownership behavior through the actual MVC controllers. */
@SpringBootTest
@AutoConfigureMockMvc
class AuthorizationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PatientService patientService;

    @MockitoBean
    private AppointmentService appointmentService;

    @Test
    void patientCanAccessOwnAppointment() throws Exception {
        when(appointmentService.getAppointmentById("APT-000001"))
                .thenReturn(appointment("PAT-000001", "DOC-000001"));

        mockMvc.perform(get("/api/v1/appointments/APT-000001")
                        .header("X-User-Id", "PAT-000001")
                        .header("X-User-Role", "PATIENT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.patientId").value("PAT-000001"));
    }

    @Test
    void patientCannotAccessAnotherPatientsAppointment() throws Exception {
        when(appointmentService.getAppointmentById("APT-000002"))
                .thenReturn(appointment("PAT-000002", "DOC-000001"));

        mockMvc.perform(get("/api/v1/appointments/APT-000002")
                        .header("X-User-Id", "PAT-000001")
                        .header("X-User-Role", "PATIENT"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Forbidden"));
    }

    @Test
    void patientCannotPerformAdminOperation() throws Exception {
        mockMvc.perform(get("/api/v1/patients")
                        .header("X-User-Id", "PAT-000001")
                        .header("X-User-Role", "PATIENT"))
                .andExpect(status().isForbidden());

        verify(patientService, never()).getAllPatients();

        mockMvc.perform(get("/api/v1/doctors")
                        .header("X-User-Id", "PAT-000001")
                        .header("X-User-Role", "PATIENT"))
                .andExpect(status().isForbidden());
    }

    @Test
    void doctorCanAccessAndConfirmAssignedAppointment() throws Exception {
        AppointmentResponse assigned =
                appointment("PAT-000001", "DOC-000001");
        when(appointmentService.getAppointmentById("APT-000001"))
                .thenReturn(assigned);
        when(appointmentService.updateAppointment(
                org.mockito.ArgumentMatchers.eq("APT-000001"), any()))
                .thenReturn(assigned);

        mockMvc.perform(put("/api/v1/appointments/APT-000001")
                        .header("X-User-Id", "DOC-000001")
                        .header("X-User-Role", "DOCTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody("DOC-000001", "CONFIRMED")))
                .andExpect(status().isOk());
    }

    @Test
    void doctorCannotPerformAdminOperation() throws Exception {
        mockMvc.perform(get("/api/v1/patients")
                        .header("X-User-Id", "DOC-000001")
                        .header("X-User-Role", "DOCTOR"))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanPerformAdministrativeOperation() throws Exception {
        mockMvc.perform(get("/api/v1/patients")
                        .header("X-User-Id", "LOCAL-ADMIN")
                        .header("X-User-Role", "ADMIN"))
                .andExpect(status().isOk());

        verify(patientService).getAllPatients();

        mockMvc.perform(get("/api/v1/doctors")
                        .header("X-User-Id", "LOCAL-ADMIN")
                        .header("X-User-Role", "ADMIN"))
                .andExpect(status().isOk());
    }

    @Test
    void staleAppointmentUpdateReturnsConflictWithoutPersistenceDetails()
            throws Exception {
        AppointmentResponse existing =
                appointment("PAT-000001", "DOC-000001");
        when(appointmentService.getAppointmentById("APT-000001"))
                .thenReturn(existing);
        when(appointmentService.updateAppointment(
                org.mockito.ArgumentMatchers.eq("APT-000001"), any()))
                .thenThrow(new AppointmentConflictException(
                        "Appointment was modified by another request. "
                                + "Refresh and try again.",
                        new RuntimeException("provider detail")));

        mockMvc.perform(put("/api/v1/appointments/APT-000001")
                        .header("X-User-Id", "LOCAL-ADMIN")
                        .header("X-User-Role", "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody("DOC-000001", "CONFIRMED")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        "Appointment was modified by another request. "
                                + "Refresh and try again."))
                .andExpect(jsonPath("$.message").value(
                        org.hamcrest.Matchers.not(
                                org.hamcrest.Matchers.containsString(
                                        "provider detail"))));
    }

    @Test
    void databaseSlotConflictReturnsConflictWithoutSqlDetails()
            throws Exception {
        when(appointmentService.getAppointmentById("APT-000001"))
                .thenReturn(appointment("PAT-000001", "DOC-000001"));
        when(appointmentService.updateAppointment(
                org.mockito.ArgumentMatchers.eq("APT-000001"), any()))
                .thenThrow(new AppointmentConflictException(
                        "Doctor slot is already booked.",
                        new RuntimeException("unique index SQL detail")));

        mockMvc.perform(put("/api/v1/appointments/APT-000001")
                        .header("X-User-Id", "LOCAL-ADMIN")
                        .header("X-User-Role", "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody("DOC-000001", "CONFIRMED")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("Doctor slot is already booked."));
    }

    private AppointmentResponse appointment(
            String patientId, String doctorId) {
        return AppointmentResponse.builder()
                .appointmentId("APT-000001")
                .patientId(patientId)
                .doctorId(doctorId)
                .appointmentDate(LocalDate.now().plusDays(1))
                .appointmentTime(LocalTime.of(10, 0))
                .appointmentStatus(AppointmentStatus.SCHEDULED)
                .build();
    }

    private String updateBody(String doctorId, String status) {
        return """
                {
                  "doctorId": "%s",
                  "appointmentDate": "%s",
                  "appointmentTime": "10:00:00",
                  "appointmentStatus": "%s"
                }
                """.formatted(
                doctorId,
                LocalDate.now().plusDays(1),
                status);
    }
}
