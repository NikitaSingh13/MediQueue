
package com.mediqueue.patient_service.dto.request;

import com.mediqueue.patient_service.enums.BloodGroup;
import com.mediqueue.patient_service.enums.Gender;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDate;

/**
 * Defines validated client input for registering a patient.
 * Bean Validation rejects incomplete or malformed requests before service logic.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreatePatientRequest {

        @NotBlank(message = "First name is required")
        @Size(max = 100)
        private String firstName;

        @NotBlank(message = "Last name is required")
        @Size(max = 100)
        private String lastName;

        @NotBlank(message = "Email is required")
        @Email(message = "Invalid email format")
        @Size(max = 255)
        private String email;

        @NotBlank(message = "Phone number is required")
        @Size(max = 20)
        private String phone;

        @NotNull(message = "Gender is required")
        private Gender gender;

        @NotNull(message = "Date of birth is required")
        private LocalDate dateOfBirth;

        private BloodGroup bloodGroup;
}
