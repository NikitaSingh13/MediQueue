package com.mediqueue.patient_service.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class CreateDoctorRequest {
    @NotBlank @Size(max = 50) private String doctorId;
    @NotBlank @Size(max = 150) private String name;
    @NotBlank @Email @Size(max = 255) private String email;
    @NotBlank @Size(max = 100) private String department;
    private boolean active;
}
