package com.mediqueue.patient_service.service;

import com.mediqueue.patient_service.entity.Doctor;
import com.mediqueue.patient_service.exception.BusinessValidationException;
import com.mediqueue.patient_service.exception.ResourceNotFoundException;
import com.mediqueue.patient_service.exception.DuplicateResourceException;
import com.mediqueue.patient_service.repository.AppointmentRepository;
import com.mediqueue.patient_service.repository.DoctorRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalTime;

/** Selects doctors deterministically; clinical AI never chooses a doctor. */
@Service
@RequiredArgsConstructor
public class DoctorAllocationService {
    private final DoctorRepository doctorRepository;
    private final AppointmentRepository appointmentRepository;

    /** Validates a preference or chooses the lowest-ID eligible doctor. */
    public Doctor allocate(String requestedDoctorId, String department,
                           LocalDate date, LocalTime time) {
        if (requestedDoctorId != null && !requestedDoctorId.isBlank()) {
            Doctor requested = find(requestedDoctorId.trim());
            validateEligible(requested, department, date, time);
            return requested;
        }
        return doctorRepository
                .findAllByDepartmentIgnoreCaseAndActiveTrueOrderByDoctorIdAsc(department.trim())
                .stream()
                .filter(doctor -> isAvailable(doctor.getDoctorId(), date, time))
                .findFirst()
                .orElseThrow(() -> new BusinessValidationException(
                        "No active doctor is available in department " + department + "."));
    }

    public void validateForAssignment(String doctorId,
                                      LocalDate date, LocalTime time) {
        Doctor doctor = find(doctorId);
        if (!doctor.isActive())
            throw new BusinessValidationException("Doctor is inactive: " + doctorId);
        if (!isAvailable(doctorId, date, time))
            throw new DuplicateResourceException("Doctor slot is already booked.");
    }

    private Doctor find(String doctorId) {
        return doctorRepository.findByDoctorId(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Doctor not found: " + doctorId));
    }

    private void validateEligible(Doctor doctor, String department,
                                  LocalDate date, LocalTime time) {
        if (!doctor.isActive())
            throw new BusinessValidationException("Doctor is inactive: " + doctor.getDoctorId());
        if (!doctor.getDepartment().equalsIgnoreCase(department.trim()))
            throw new BusinessValidationException(
                    "Doctor department does not match triage recommendation.");
        if (!isAvailable(doctor.getDoctorId(), date, time))
            throw new DuplicateResourceException("Doctor slot is already booked.");
    }

    private boolean isAvailable(String doctorId, LocalDate date, LocalTime time) {
        return !appointmentRepository.existsByDoctorIdAndAppointmentDateAndAppointmentTime(
                doctorId, date, time);
    }
}
