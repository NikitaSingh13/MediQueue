package com.mediqueue.triage_service.controller;

import com.mediqueue.triage_service.dto.request.CreateTriageRequest;
import com.mediqueue.triage_service.dto.request.UpdateTriageRequest;
import com.mediqueue.triage_service.dto.response.TriageResponse;
import com.mediqueue.triage_service.service.TriageService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Exposes public CRUD operations for triage records as JSON REST endpoints.
 */
@RestController
@RequestMapping("/api/v1/triages")
@RequiredArgsConstructor
public class TriageController {

    private final TriageService triageService;

    /**
     * Creates a manual triage using the supplied severity.
     */
    @PostMapping
    public ResponseEntity<TriageResponse> createTriage(
            @Valid @RequestBody CreateTriageRequest request) {

        TriageResponse response = triageService.createTriage(request);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(response);
    }

    /**
     * Retrieves a triage by its business identifier.
     */
    @GetMapping("/{triageId}")
    public ResponseEntity<TriageResponse> getTriageById(
            @PathVariable String triageId) {

        return ResponseEntity.ok(
                triageService.getTriageById(triageId)
        );
    }

    /**
     * Retrieves the single triage associated with a patient.
     */
    @GetMapping("/patient/{patientId}")
    public ResponseEntity<TriageResponse> getTriageByPatientId(
            @PathVariable String patientId) {

        return ResponseEntity.ok(
                triageService.getTriageByPatientId(patientId)
        );
    }

    /**
     * Retrieves all triage records.
     */
    @GetMapping
    public ResponseEntity<List<TriageResponse>> getAllTriages() {

        return ResponseEntity.ok(
                triageService.getAllTriages()
        );
    }

    /**
     * Updates triage details and recalculates derived priority values.
     */
    @PutMapping("/{triageId}")
    public ResponseEntity<TriageResponse> updateTriage(
            @PathVariable String triageId,
            @Valid @RequestBody UpdateTriageRequest request) {

        return ResponseEntity.ok(
                triageService.updateTriage(triageId, request)
        );
    }

    /**
     * Permanently removes a triage record.
     */
    @DeleteMapping("/{triageId}")
    public ResponseEntity<Void> deleteTriage(
            @PathVariable String triageId) {

        triageService.deleteTriage(triageId);

        return ResponseEntity.noContent().build();
    }
}
