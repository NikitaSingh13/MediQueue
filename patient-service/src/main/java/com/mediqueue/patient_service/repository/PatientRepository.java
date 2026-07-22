package com.mediqueue.patient_service.repository;

import com.mediqueue.patient_service.entity.Patient;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * Repository interface for performing CRUD and query operations on {@link Patient} entities.
 *
 * <p>Provides Spring Data JPA derived query methods for retrieving patients
 * using business identifiers such as patient ID, email, and phone number.</p>
 *
 * @author Nikita
 */
public interface PatientRepository extends JpaRepository<Patient, Long> {

    /**
     * Finds a patient by the business patient ID.
     *
     * @param patientId unique business identifier of the patient
     * @return an {@link Optional} containing the patient if found,
     * otherwise {@link Optional#empty()}
     */
    Optional<Patient> findByPatientId(String patientId);

    /**
     * Finds a patient by email address.
     *
     * @param email patient's email
     * @return an {@link Optional} containing the patient if found,
     * otherwise {@link Optional#empty()}
     */
    Optional<Patient> findByEmail(String email);

    /**
     * Finds a patient by phone number.
     *
     * @param phone patient's phone number
     * @return an {@link Optional} containing the patient if found,
     * otherwise {@link Optional#empty()}
     */
    Optional<Patient> findByPhone(String phone);

    /**
     * Checks whether a patient already exists with the given email.
     *
     * @param email patient's email
     * @return {@code true} if a patient exists, otherwise {@code false}
     */
    boolean existsByEmail(String email);

    /**
     * Checks whether a patient already exists with the given phone number.
     *
     * @param phone patient's phone number
     * @return {@code true} if a patient exists, otherwise {@code false}
     */
    boolean existsByPhone(String phone);

    /**
     * Checks whether a patient already exists with the given business patient ID.
     *
     * @param patientId unique business patient identifier
     * @return {@code true} if a patient exists, otherwise {@code false}
     */
    boolean existsByPatientId(String patientId);
}