package com.mediqueue.triage_service.dto.request;

import com.mediqueue.triage_service.enums.Severity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

/**
 * Defines validated input for manually creating a triage record.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateTriageRequest {

    @NotBlank(message = "Patient ID is required")
    @Size(max = 20)
    private String patientId;

    @NotNull(message = "Severity is required")
    private Severity severity;

    @NotBlank(message = "Symptoms are required")
    @Size(max = 1000)
    private String symptoms;

    @NotBlank(message = "Department is required")
    @Size(max = 100)
    private String department;

    @Size(max = 100)
    private String assignedDoctor;
}
