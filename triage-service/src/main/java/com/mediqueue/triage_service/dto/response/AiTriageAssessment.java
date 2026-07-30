package com.mediqueue.triage_service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Structured Spring AI result before queue-specific business logic is applied.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AiTriageAssessment {

    private String priority;
    private Integer estimatedWaitTime;
    private String recommendedDepartment;
}
