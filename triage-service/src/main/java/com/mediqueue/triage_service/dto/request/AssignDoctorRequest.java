package com.mediqueue.triage_service.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter @Setter
public class AssignDoctorRequest {
    @NotBlank private String doctorId;
}
