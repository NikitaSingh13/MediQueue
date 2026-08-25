package com.mediqueue.triage_service.dto.request;

import com.mediqueue.triage_service.enums.TriageStatus;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Requests one queue lifecycle transition without replacing clinical data. */
@Getter
@Setter
@NoArgsConstructor
public class UpdateTriageStatusRequest {
    @NotNull(message = "Status is required")
    private TriageStatus status;
}
