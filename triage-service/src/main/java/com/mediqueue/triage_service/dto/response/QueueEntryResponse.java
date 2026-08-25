package com.mediqueue.triage_service.dto.response;

import com.mediqueue.triage_service.enums.Severity;
import com.mediqueue.triage_service.enums.TriageStatus;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

/** One active triage with its current, dynamically calculated queue position. */
@Getter
@Builder
public class QueueEntryResponse {
    private Integer position;
    private String triageId;
    private String patientId;
    private Severity severity;
    private TriageStatus status;
    private Integer priorityScore;
    private Integer estimatedWaitMinutes;
    private String department;
    private String assignedDoctor;
    private LocalDateTime createdAt;
}
