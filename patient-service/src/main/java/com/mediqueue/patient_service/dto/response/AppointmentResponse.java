package com.mediqueue.patient_service.dto.response;

import com.mediqueue.patient_service.enums.AppointmentStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Returns persisted appointment data and, during creation, triage enrichment.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AppointmentResponse {

    private String appointmentId;
    private String patientId;
    private String doctorId;
    private LocalDate appointmentDate;
    private LocalTime appointmentTime;
    private AppointmentStatus appointmentStatus;
    private String priority;
    private Integer estimatedWaitTime;
    private String recommendedDepartment;
    private Integer queuePosition;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long version;
}
