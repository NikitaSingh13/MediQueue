package com.mediqueue.triage_service;

import com.mediqueue.triage_service.dto.request.CreateTriageRequest;
import com.mediqueue.triage_service.dto.response.QueueEntryResponse;
import com.mediqueue.triage_service.dto.response.TriageResponse;
import com.mediqueue.triage_service.enums.Severity;
import com.mediqueue.triage_service.enums.TriageStatus;
import com.mediqueue.triage_service.service.TriageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import com.mediqueue.triage_service.service.AiTriageService;
import com.mediqueue.triage_service.repository.TriageRepository;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class QueueWorkflowIntegrationTest {

    @Autowired private TriageService triageService;
    @Autowired private TriageRepository triageRepository;
    @MockitoBean private AiTriageService aiTriageService;

    @BeforeEach
    void clearQueue() {
        triageRepository.deleteAll();
    }

    @AfterEach
    void cleanUpQueue() {
        triageRepository.deleteAll();
    }

    @Test
    void higherPriorityComesFirstAndEqualPriorityIsFifo() throws Exception {
        TriageResponse firstHigh = create("PAT-HIGH-1", Severity.HIGH);
        Thread.sleep(5);
        TriageResponse secondHigh = create("PAT-HIGH-2", Severity.HIGH);
        create("PAT-LOW", Severity.LOW);

        List<QueueEntryResponse> queue = triageService.getActiveQueue("emergency");

        assertThat(queue).extracting(QueueEntryResponse::getPatientId)
                .containsExactly("PAT-HIGH-1", "PAT-HIGH-2", "PAT-LOW");
        assertThat(queue).extracting(QueueEntryResponse::getPosition)
                .containsExactly(1, 2, 3);
        assertThat(firstHigh.getCreatedAt()).isBefore(secondHigh.getCreatedAt());
    }

    @Test
    void completedAndCancelledPatientsLeaveQueueAndPositionsChange() {
        TriageResponse ahead = create("PAT-AHEAD", Severity.CRITICAL);
        TriageResponse waiting = create("PAT-WAITING", Severity.MEDIUM);
        TriageResponse cancelled = create("PAT-CANCEL", Severity.LOW);

        assertThat(triageService.getQueuePosition("PAT-WAITING").getQueuePosition())
                .isEqualTo(2);

        triageService.updateStatus(ahead.getTriageId(), TriageStatus.IN_PROGRESS);
        triageService.updateStatus(ahead.getTriageId(), TriageStatus.COMPLETED);
        triageService.updateStatus(cancelled.getTriageId(), TriageStatus.CANCELLED);

        assertThat(triageService.getActiveQueue("Emergency"))
                .extracting(QueueEntryResponse::getPatientId)
                .containsExactly("PAT-WAITING");
        assertThat(triageService.getQueuePosition("PAT-WAITING").getQueuePosition())
                .isEqualTo(1);
        assertThat(triageService.getQueuePosition("PAT-AHEAD").isActive()).isFalse();
        assertThat(triageService.getQueuePosition("PAT-AHEAD").getQueuePosition()).isNull();
    }

    @Test
    void newHigherPriorityPatientMovesAheadWithoutMixingDepartments() {
        create("PAT-GENERAL", Severity.LOW);
        createInDepartment("PAT-ORTHO", Severity.CRITICAL, "Orthopedics");
        assertThat(triageService.getQueuePosition("PAT-GENERAL").getQueuePosition())
                .isEqualTo(1);

        create("PAT-NEW-CRITICAL", Severity.CRITICAL);

        assertThat(triageService.getActiveQueue("Emergency"))
                .extracting(QueueEntryResponse::getPatientId)
                .containsExactly("PAT-NEW-CRITICAL", "PAT-GENERAL");
        assertThat(triageService.getQueuePosition("PAT-GENERAL").getQueuePosition())
                .isEqualTo(2);
    }

    private TriageResponse create(String patientId, Severity severity) {
        return createInDepartment(patientId, severity, "Emergency");
    }

    private TriageResponse createInDepartment(
            String patientId, Severity severity, String department) {
        return triageService.createTriage(CreateTriageRequest.builder()
                .patientId(patientId)
                .severity(severity)
                .symptoms("Queue integration test")
                .department(department)
                .assignedDoctor("DOC-000001")
                .build());
    }
}
