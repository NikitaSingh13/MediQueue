package com.mediqueue.patient_service.client.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Represents the triage result returned to Patient Service through OpenFeign.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TriageAssessmentResponse {

    private String priority;
    private Integer estimatedWaitTime;
    private String recommendedDepartment;
    private Integer queuePosition;
}
