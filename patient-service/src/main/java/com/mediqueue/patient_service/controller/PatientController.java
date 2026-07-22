package com.mediqueue.patient_service.controller;

import com.mediqueue.patient_service.dto.request.CreatePatientRequest;
import com.mediqueue.patient_service.dto.request.UpdatePatientRequest;
import com.mediqueue.patient_service.dto.response.PatientResponse;
import com.mediqueue.patient_service.service.PatientService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST controller for managing patients.
 */
@RestController
@RequestMapping("/api/v1/patients")
@RequiredArgsConstructor
public class PatientController {

    private final PatientService patientService;

    /**
     * Creates a new patient.
     */
    @PostMapping
    public ResponseEntity<PatientResponse> createPatient(
            @Valid @RequestBody CreatePatientRequest request) {

        PatientResponse response = patientService.createPatient(request);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(response);
    }

    /**
     * Retrieves a patient by business patient ID.
     */
    @GetMapping("/{patientId}")
    public ResponseEntity<PatientResponse> getPatientByPatientId(
            @PathVariable String patientId) {

        return ResponseEntity.ok(
                patientService.getPatientByPatientId(patientId)
        );
    }

    /**
     * Retrieves all patients.
     */
    @GetMapping
    public ResponseEntity<List<PatientResponse>> getAllPatients() {

        return ResponseEntity.ok(
                patientService.getAllPatients()
        );
    }

    /**
     * Updates an existing patient.
     */
    @PutMapping("/{patientId}")
    public ResponseEntity<PatientResponse> updatePatient(
            @PathVariable String patientId,
            @Valid @RequestBody UpdatePatientRequest request) {

        return ResponseEntity.ok(
                patientService.updatePatient(patientId, request)
        );
    }

    /**
     * Deletes a patient.
     */
    @DeleteMapping("/{patientId}")
    public ResponseEntity<Void> deletePatient(
            @PathVariable String patientId) {

        patientService.deletePatient(patientId);

        return ResponseEntity.noContent().build();
    }
}