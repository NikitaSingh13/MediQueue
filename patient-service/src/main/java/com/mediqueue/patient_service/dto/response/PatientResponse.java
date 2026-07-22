package com.mediqueue.patient_service.dto.response;

import com.mediqueue.patient_service.enums.BloodGroup;
import com.mediqueue.patient_service.enums.Gender;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * DTO returned in patient-related API responses.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PatientResponse {

    private String patientId;

    private String firstName;

    private String lastName;

    private String email;

    private String phone;

    private Gender gender;

    private LocalDate dateOfBirth;

    private BloodGroup bloodGroup;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}