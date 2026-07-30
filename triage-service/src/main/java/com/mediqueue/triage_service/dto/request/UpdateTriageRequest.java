package com.mediqueue.triage_service.dto.request;

import com.mediqueue.triage_service.enums.Severity;
import com.mediqueue.triage_service.enums.TriageStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

/**
 * Defines the mutable clinical queue data accepted when updating a triage.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateTriageRequest {

    @NotNull(message = "Severity is required")
    private Severity severity;

    @NotNull(message = "Status is required")
    private TriageStatus status;

    @NotBlank(message = "Symptoms are required")
    @Size(max = 1000)
    private String symptoms;

    @NotBlank(message = "Department is required")
    @Size(max = 100)
    private String department;

    @Size(max = 100)
    private String assignedDoctor;
}
