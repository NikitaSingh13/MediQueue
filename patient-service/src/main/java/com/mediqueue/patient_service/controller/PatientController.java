package com.mediqueue.patient_service.controller;

import com.mediqueue.patient_service.dto.request.CreatePatientRequest;
import com.mediqueue.patient_service.dto.request.UpdatePatientRequest;
import com.mediqueue.patient_service.dto.response.PatientResponse;
import com.mediqueue.patient_service.service.PatientService;
import com.mediqueue.patient_service.service.PatientAuthorizationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Exposes patient registration and maintenance operations as JSON REST APIs.
 * Constructor injection supplies the service without controller-owned creation.
 */
@RestController
@RequestMapping("/api/v1/patients")
@RequiredArgsConstructor
public class PatientController {

    private final PatientService patientService;
    private final PatientAuthorizationService authorizationService;

    /**
     * Validates request data and registers a new patient.
     */
    @PostMapping
    public ResponseEntity<PatientResponse> createPatient(
            @RequestHeader("X-User-Role") String roles,
            @Valid @RequestBody CreatePatientRequest request) {

        authorizationService.requireAdmin(roles);

        PatientResponse response = patientService.createPatient(request);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(response);
    }

    /**
     * Retrieves a patient by public business identifier.
     */
    @GetMapping("/{patientId}")
    public ResponseEntity<PatientResponse> getPatientByPatientId(
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader("X-User-Role") String roles,
            @PathVariable String patientId) {

        authorizationService.requirePatientProfileAccess(
                userId, roles, patientId);

        return ResponseEntity.ok(
                patientService.getPatientByPatientId(patientId)
        );
    }

    /**
     * Retrieves all registered patients.
     */
    @GetMapping
    public ResponseEntity<List<PatientResponse>> getAllPatients(
            @RequestHeader("X-User-Role") String roles) {

        authorizationService.requireAdmin(roles);

        return ResponseEntity.ok(
                patientService.getAllPatients()
        );
    }

    /**
     * Updates the editable details of an existing patient.
     */
    @PutMapping("/{patientId}")
    public ResponseEntity<PatientResponse> updatePatient(
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader("X-User-Role") String roles,
            @PathVariable String patientId,
            @Valid @RequestBody UpdatePatientRequest request) {

        authorizationService.requirePatientProfileAccess(
                userId, roles, patientId);

        return ResponseEntity.ok(
                patientService.updatePatient(patientId, request)
        );
    }

    /**
     * Permanently deletes a patient when database references allow it.
     */
    @DeleteMapping("/{patientId}")
    public ResponseEntity<Void> deletePatient(
            @RequestHeader("X-User-Role") String roles,
            @PathVariable String patientId) {

        authorizationService.requireAdmin(roles);

        patientService.deletePatient(patientId);

        return ResponseEntity.noContent().build();
    }
}
