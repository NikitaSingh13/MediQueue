package com.mediqueue.patient_service.controller;

import com.mediqueue.patient_service.dto.request.*;
import com.mediqueue.patient_service.dto.response.DoctorResponse;
import com.mediqueue.patient_service.service.DoctorService;
import com.mediqueue.patient_service.service.PatientAuthorizationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController @RequestMapping("/api/v1/doctors") @RequiredArgsConstructor
public class DoctorController {
    private final DoctorService doctorService;
    private final PatientAuthorizationService authorizationService;

    @PostMapping
    public ResponseEntity<DoctorResponse> create(@RequestHeader("X-User-Role") String roles,
            @Valid @RequestBody CreateDoctorRequest request) {
        authorizationService.requireAdmin(roles);
        return ResponseEntity.status(HttpStatus.CREATED).body(doctorService.createDoctor(request));
    }
    @GetMapping
    public List<DoctorResponse> all(@RequestHeader("X-User-Role") String roles) {
        authorizationService.requireAdmin(roles); return doctorService.getAllDoctors();
    }
    @GetMapping("/{doctorId}")
    public DoctorResponse one(@RequestHeader("X-User-Role") String roles,
            @PathVariable String doctorId) {
        authorizationService.requireAdmin(roles); return doctorService.getDoctor(doctorId);
    }
    @PutMapping("/{doctorId}")
    public DoctorResponse update(@RequestHeader("X-User-Role") String roles,
            @PathVariable String doctorId, @Valid @RequestBody UpdateDoctorRequest request) {
        authorizationService.requireAdmin(roles); return doctorService.updateDoctor(doctorId, request);
    }
}
