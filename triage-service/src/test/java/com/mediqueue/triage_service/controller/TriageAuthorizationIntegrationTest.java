package com.mediqueue.triage_service.controller;

import com.mediqueue.triage_service.dto.response.TriageResponse;
import com.mediqueue.triage_service.enums.Severity;
import com.mediqueue.triage_service.enums.TriageStatus;
import com.mediqueue.triage_service.service.TriageService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.mockito.ArgumentMatchers.eq;

@SpringBootTest
@AutoConfigureMockMvc
class TriageAuthorizationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TriageService triageService;

    @Test
    void patientCanAccessOwnTriageButNotAnotherPatientsTriage()
            throws Exception {
        when(triageService.getTriageByPatientId("PAT-000001"))
                .thenReturn(triage("PAT-000001", "DOC-000001"));
        when(triageService.getTriageByPatientId("PAT-000002"))
                .thenReturn(triage("PAT-000002", "DOC-000001"));

        mockMvc.perform(get("/api/v1/triages/patient/PAT-000001")
                        .header("X-User-Id", "PAT-000001")
                        .header("X-User-Role", "PATIENT"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/triages/patient/PAT-000002")
                        .header("X-User-Id", "PAT-000001")
                        .header("X-User-Role", "PATIENT"))
                .andExpect(status().isForbidden());
    }

    @Test
    void doctorCanAccessAssignedTriageOnly() throws Exception {
        when(triageService.getTriageById("TRI-000001"))
                .thenReturn(triage("PAT-000001", "DOC-000001"));
        when(triageService.getTriageById("TRI-000002"))
                .thenReturn(triage("PAT-000002", "DOC-000002"));

        mockMvc.perform(get("/api/v1/triages/TRI-000001")
                        .header("X-User-Id", "DOC-000001")
                        .header("X-User-Role", "DOCTOR"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/triages/TRI-000002")
                        .header("X-User-Id", "DOC-000001")
                        .header("X-User-Role", "DOCTOR"))
                .andExpect(status().isForbidden());
    }

    @Test
    void patientCanViewOwnPositionButCannotChangeAnotherPatientsState()
            throws Exception {
        when(triageService.getTriageByPatientId("PAT-000001"))
                .thenReturn(triage("PAT-000001", "DOC-000001"));
        when(triageService.getTriageById("TRI-000002"))
                .thenReturn(triage("PAT-000002", "DOC-000001"));

        mockMvc.perform(get("/api/v1/triages/patient/PAT-000001/position")
                        .header("X-User-Id", "PAT-000001")
                        .header("X-User-Role", "PATIENT"))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/v1/triages/TRI-000002/status")
                        .header("X-User-Id", "PAT-000001")
                        .header("X-User-Role", "PATIENT")
                        .contentType("application/json")
                        .content("{\"status\":\"CANCELLED\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void assignedDoctorCanOperateButUnassignedDoctorCannot() throws Exception {
        when(triageService.getTriageById("TRI-000001"))
                .thenReturn(triage("PAT-000001", "DOC-000001"));
        when(triageService.updateStatus(eq("TRI-000001"), eq(TriageStatus.IN_PROGRESS)))
                .thenReturn(triage("PAT-000001", "DOC-000001"));

        mockMvc.perform(patch("/api/v1/triages/TRI-000001/status")
                        .header("X-User-Id", "DOC-000001")
                        .header("X-User-Role", "DOCTOR")
                        .contentType("application/json")
                        .content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/v1/triages/TRI-000001/status")
                        .header("X-User-Id", "DOC-OTHER")
                        .header("X-User-Role", "DOCTOR")
                        .contentType("application/json")
                        .content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanManageQueueState() throws Exception {
        when(triageService.getTriageById("TRI-000001"))
                .thenReturn(triage("PAT-000001", "DOC-000001"));
        when(triageService.updateStatus(eq("TRI-000001"), eq(TriageStatus.CANCELLED)))
                .thenReturn(triage("PAT-000001", "DOC-000001"));

        mockMvc.perform(patch("/api/v1/triages/TRI-000001/status")
                        .header("X-User-Id", "ADM-000001")
                        .header("X-User-Role", "ADMIN")
                        .contentType("application/json")
                        .content("{\"status\":\"CANCELLED\"}"))
                .andExpect(status().isOk());
    }

    private TriageResponse triage(String patientId, String doctorId) {
        return TriageResponse.builder()
                .triageId("TRI-000001")
                .patientId(patientId)
                .severity(Severity.MEDIUM)
                .status(TriageStatus.WAITING)
                .priorityScore(50)
                .estimatedWaitMinutes(30)
                .symptoms("Fever")
                .assignedDoctor(doctorId)
                .department("General Medicine")
                .build();
    }
}
