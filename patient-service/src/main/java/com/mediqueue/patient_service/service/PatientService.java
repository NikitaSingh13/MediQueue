package com.mediqueue.patient_service.service;

import com.mediqueue.patient_service.dto.request.CreatePatientRequest;
import com.mediqueue.patient_service.dto.request.UpdatePatientRequest;
import com.mediqueue.patient_service.dto.response.PatientResponse;
import com.mediqueue.patient_service.entity.Patient;
import com.mediqueue.patient_service.exception.DuplicateResourceException;
import com.mediqueue.patient_service.exception.ResourceNotFoundException;
import com.mediqueue.patient_service.mapper.PatientMapper;
import com.mediqueue.patient_service.repository.PatientRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Implements patient registration and maintenance using transactional JPA
 * operations. Spring manages this class because of {@code @Service}.
 */
@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class PatientService {

    /** Performs database operations for patient entities. */
    private final PatientRepository patientRepository;
    /** Keeps entity details separate from public API models. */
    private final PatientMapper patientMapper;

    /**
     * Creates a new patient.
     *
     * @param request patient creation request
     * @return created patient
     */
    public PatientResponse createPatient(CreatePatientRequest request) {

        log.info("Creating patient with email {}", request.getEmail());

        validateDuplicatePatient(request);

        Patient patient = patientMapper.toEntity(request);

        /*
         * The database ID must exist before the readable business ID can be derived.
         */
        patient = patientRepository.save(patient);

        /*
         * The business ID gives API clients a stable domain-style identifier.
         */
        patient.setPatientId(generatePatientId(patient.getId()));

        /*
         * Saving again persists the business ID in the same local transaction.
         */
        patient = patientRepository.save(patient);

        log.info("Patient created successfully with Patient ID {}",
                patient.getPatientId());

        return patientMapper.toResponse(patient);
    }

    /**
     * Returns patient using business patient ID.
     */
    @Transactional(readOnly = true)
    public PatientResponse getPatientByPatientId(String patientId) {

        log.info("Fetching patient {}", patientId);

        Patient patient = patientRepository.findByPatientId(patientId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Patient not found : " + patientId));

        return patientMapper.toResponse(patient);
    }

    /**
     * Returns all patients.
     */
    @Transactional(readOnly = true)
    public List<PatientResponse> getAllPatients() {

        log.info("Fetching all patients");

        return patientRepository.findAll()
                .stream()
                .map(patientMapper::toResponse)
                .toList();
    }

    /**
     * Updates patient information.
     */
    public PatientResponse updatePatient(String patientId,
                                         UpdatePatientRequest request) {

        log.info("Updating patient {}", patientId);

        Patient patient = patientRepository.findByPatientId(patientId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Patient not found : " + patientId));

        patientMapper.updateEntity(request, patient);

        patient = patientRepository.save(patient);

        log.info("Patient {} updated successfully", patientId);

        return patientMapper.toResponse(patient);
    }

    /**
     * Deletes patient.
     */
    public void deletePatient(String patientId) {

        log.info("Deleting patient {}", patientId);

        Patient patient = patientRepository.findByPatientId(patientId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Patient not found : " + patientId));

        patientRepository.delete(patient);

        log.info("Patient {} deleted successfully", patientId);
    }

    /**
     * Validates duplicate email and phone number.
     */
    private void validateDuplicatePatient(CreatePatientRequest request) {

        if (patientRepository.existsByEmail(request.getEmail())) {
            throw new DuplicateResourceException(
                    "Email already exists.");
        }

        if (patientRepository.existsByPhone(request.getPhone())) {
            throw new DuplicateResourceException(
                    "Phone number already exists.");
        }
    }

    /**
     * Generates business patient ID.
     */
    private String generatePatientId(Long id) {
        return String.format("PAT-%06d", id);
    }
}
