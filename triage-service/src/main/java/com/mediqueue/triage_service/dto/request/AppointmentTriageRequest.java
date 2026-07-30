package com.mediqueue.triage_service.dto.request;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Defines the internal request used to assess an appointment through Spring AI.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AppointmentTriageRequest {

    @NotBlank(message = "Patient ID is required")
    @Size(max = 20)
    private String patientId;

    @NotBlank(message = "Doctor ID is required")
    @Size(max = 50)
    private String doctorId;

    @NotNull(message = "Appointment date is required")
    @FutureOrPresent
    private LocalDate appointmentDate;

    @NotNull(message = "Appointment time is required")
    private LocalTime appointmentTime;

    @NotBlank(message = "Symptoms are required")
    @Size(max = 1000)
    private String symptoms;
}
