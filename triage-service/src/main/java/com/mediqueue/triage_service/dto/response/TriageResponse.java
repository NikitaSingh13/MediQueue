package com.mediqueue.triage_service.dto.response;

import com.mediqueue.triage_service.enums.Severity;
import com.mediqueue.triage_service.enums.TriageStatus;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Exposes triage information without returning the persistence entity directly.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TriageResponse {

    private String triageId;
    private String patientId;

    private Severity severity;
    private TriageStatus status;

    private Integer priorityScore;
    private Integer estimatedWaitMinutes;

    private String symptoms;
    private String assignedDoctor;
    private String department;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
