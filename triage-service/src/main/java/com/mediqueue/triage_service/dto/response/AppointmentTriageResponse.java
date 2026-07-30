package com.mediqueue.triage_service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Returns the validated AI assessment and calculated queue position to
 * Patient Service.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AppointmentTriageResponse {

    private String priority;
    private Integer estimatedWaitTime;
    private String recommendedDepartment;
    private Integer queuePosition;
}
