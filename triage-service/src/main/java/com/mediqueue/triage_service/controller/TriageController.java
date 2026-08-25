package com.mediqueue.triage_service.controller;

import com.mediqueue.triage_service.dto.request.CreateTriageRequest;
import com.mediqueue.triage_service.dto.request.UpdateTriageRequest;
import com.mediqueue.triage_service.dto.request.UpdateTriageStatusRequest;
import com.mediqueue.triage_service.dto.response.QueueEntryResponse;
import com.mediqueue.triage_service.dto.response.QueuePositionResponse;
import com.mediqueue.triage_service.dto.response.TriageResponse;
import com.mediqueue.triage_service.service.TriageService;
import com.mediqueue.triage_service.service.TriageAuthorizationService;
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
    private final TriageAuthorizationService authorizationService;

    /**
     * Creates a manual triage using the supplied severity.
     */
    @PostMapping
    public ResponseEntity<TriageResponse> createTriage(
            @RequestHeader("X-User-Role") String roles,
            @Valid @RequestBody CreateTriageRequest request) {

        authorizationService.requireAdmin(roles);

        TriageResponse response = triageService.createTriage(request);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(response);
    }

    /**
     * Retrieves a triage by its business identifier.
     */
    @GetMapping("/{triageId}")
    public ResponseEntity<TriageResponse> getTriageById(
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader("X-User-Role") String roles,
            @PathVariable String triageId) {
        TriageResponse triage = triageService.getTriageById(triageId);
        authorizationService.requireTriageAccess(userId, roles, triage);
        return ResponseEntity.ok(triage);
    }

    /**
     * Retrieves the single triage associated with a patient.
     */
    @GetMapping("/patient/{patientId}")
    public ResponseEntity<TriageResponse> getTriageByPatientId(
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader("X-User-Role") String roles,
            @PathVariable String patientId) {
        TriageResponse triage = triageService.getTriageByPatientId(patientId);
        authorizationService.requireTriageAccess(userId, roles, triage);
        return ResponseEntity.ok(triage);
    }

    /**
     * Retrieves all triage records.
     */
    @GetMapping
    public ResponseEntity<List<TriageResponse>> getAllTriages(
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader("X-User-Role") String roles) {

        if (authorizationService.hasRole(roles, "DOCTOR")) {
            return ResponseEntity.ok(
                    triageService.getTriagesByDoctorId(userId));
        }

        authorizationService.requireAdmin(roles);

        return ResponseEntity.ok(
                triageService.getAllTriages()
        );
    }

    /**
     * Updates triage details and recalculates derived priority values.
     */
    @PutMapping("/{triageId}")
    public ResponseEntity<TriageResponse> updateTriage(
            @RequestHeader("X-User-Role") String roles,
            @PathVariable String triageId,
            @Valid @RequestBody UpdateTriageRequest request) {

        authorizationService.requireAdmin(roles);

        return ResponseEntity.ok(
                triageService.updateTriage(triageId, request)
        );
    }

    /** Returns active triages for one department with canonical positions. */
    @GetMapping("/queue")
    public ResponseEntity<List<QueueEntryResponse>> getActiveQueue(
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader("X-User-Role") String roles,
            @RequestParam String department) {
        List<QueueEntryResponse> queue = triageService.getActiveQueue(department);
        if (authorizationService.hasRole(roles, "DOCTOR")) {
            return ResponseEntity.ok(queue.stream()
                    .filter(entry -> userId.equals(entry.getAssignedDoctor()))
                    .toList());
        }
        authorizationService.requireAdmin(roles);
        return ResponseEntity.ok(queue);
    }

    /** Returns a patient's current dynamic queue position. */
    @GetMapping("/patient/{patientId}/position")
    public ResponseEntity<QueuePositionResponse> getQueuePosition(
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader("X-User-Role") String roles,
            @PathVariable String patientId) {
        TriageResponse triage = triageService.getTriageByPatientId(patientId);
        authorizationService.requireTriageAccess(userId, roles, triage);
        return ResponseEntity.ok(triageService.getQueuePosition(patientId));
    }

    /** Changes only the lifecycle state of an existing triage. */
    @PatchMapping("/{triageId}/status")
    public ResponseEntity<TriageResponse> updateStatus(
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader("X-User-Role") String roles,
            @PathVariable String triageId,
            @Valid @RequestBody UpdateTriageStatusRequest request) {
        TriageResponse triage = triageService.getTriageById(triageId);
        authorizationService.requireQueueStateChange(
                userId, roles, triage, request.getStatus());
        return ResponseEntity.ok(
                triageService.updateStatus(triageId, request.getStatus()));
    }

    /**
     * Permanently removes a triage record.
     */
    @DeleteMapping("/{triageId}")
    public ResponseEntity<Void> deleteTriage(
            @RequestHeader("X-User-Role") String roles,
            @PathVariable String triageId) {

        authorizationService.requireAdmin(roles);

        triageService.deleteTriage(triageId);

        return ResponseEntity.noContent().build();
    }
}
