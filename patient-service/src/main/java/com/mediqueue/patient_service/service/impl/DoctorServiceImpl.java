package com.mediqueue.patient_service.service.impl;

import com.mediqueue.patient_service.dto.request.*;
import com.mediqueue.patient_service.dto.response.DoctorResponse;
import com.mediqueue.patient_service.entity.Doctor;
import com.mediqueue.patient_service.exception.DuplicateResourceException;
import com.mediqueue.patient_service.exception.ResourceNotFoundException;
import com.mediqueue.patient_service.repository.DoctorRepository;
import com.mediqueue.patient_service.service.DoctorService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service @RequiredArgsConstructor @Transactional
public class DoctorServiceImpl implements DoctorService {
    private final DoctorRepository repository;

    public DoctorResponse createDoctor(CreateDoctorRequest request) {
        if (repository.existsByDoctorId(request.getDoctorId()))
            throw new DuplicateResourceException("Doctor ID already exists.");
        if (repository.existsByEmail(request.getEmail()))
            throw new DuplicateResourceException("Doctor email already exists.");
        return toResponse(repository.save(Doctor.builder()
                .doctorId(request.getDoctorId().trim()).name(request.getName().trim())
                .email(request.getEmail().trim()).department(request.getDepartment().trim())
                .active(request.isActive()).build()));
    }

    @Transactional(readOnly = true)
    public DoctorResponse getDoctor(String doctorId) { return toResponse(find(doctorId)); }

    @Transactional(readOnly = true)
    public List<DoctorResponse> getAllDoctors() {
        return repository.findAll().stream().map(this::toResponse).toList();
    }

    public DoctorResponse updateDoctor(String doctorId, UpdateDoctorRequest request) {
        Doctor doctor = find(doctorId);
        doctor.setName(request.getName().trim());
        doctor.setEmail(request.getEmail().trim());
        doctor.setDepartment(request.getDepartment().trim());
        doctor.setActive(request.isActive());
        return toResponse(repository.save(doctor));
    }

    private Doctor find(String doctorId) {
        return repository.findByDoctorId(doctorId).orElseThrow(() ->
                new ResourceNotFoundException("Doctor not found: " + doctorId));
    }

    private DoctorResponse toResponse(Doctor d) {
        return DoctorResponse.builder().doctorId(d.getDoctorId()).name(d.getName())
                .email(d.getEmail()).department(d.getDepartment()).active(d.isActive())
                .createdAt(d.getCreatedAt()).updatedAt(d.getUpdatedAt()).version(d.getVersion()).build();
    }
}
