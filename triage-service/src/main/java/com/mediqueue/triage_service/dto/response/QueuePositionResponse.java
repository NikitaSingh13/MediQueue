package com.mediqueue.triage_service.dto.response;

import com.mediqueue.triage_service.enums.TriageStatus;
import lombok.Builder;
import lombok.Getter;

/** A patient's current position; terminal triages have a null position. */
@Getter
@Builder
public class QueuePositionResponse {
    private String triageId;
    private String patientId;
    private String department;
    private TriageStatus status;
    private boolean active;
    private Integer queuePosition;
    private Integer priorityScore;
    private Integer estimatedWaitMinutes;
}
