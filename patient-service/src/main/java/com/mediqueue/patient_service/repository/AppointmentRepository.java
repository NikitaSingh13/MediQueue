package com.mediqueue.patient_service.repository;

import com.mediqueue.patient_service.entity.Appointment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

/**
 * Provides Spring Data JPA persistence and derived queries for appointments.
 * Repository method names are translated into queries automatically.
 */
public interface AppointmentRepository
        extends JpaRepository<Appointment, Long> {

    /**
     * Finds an appointment by its public business identifier.
     */
    Optional<Appointment> findByAppointmentId(String appointmentId);

    /**
     * Returns a patient's appointments in chronological order.
     */
    List<Appointment> findAllByPatientIdOrderByAppointmentDateAscAppointmentTimeAsc(
            String patientId);

    /** Returns appointments assigned to one doctor in chronological order. */
    List<Appointment> findAllByDoctorIdOrderByAppointmentDateAscAppointmentTimeAsc(
            String doctorId);

    /**
     * Checks whether a doctor's time slot is already occupied.
     */
    boolean existsByDoctorIdAndAppointmentDateAndAppointmentTime(
            String doctorId,
            LocalDate appointmentDate,
            LocalTime appointmentTime);

    /**
     * Checks slot availability while excluding the appointment being updated.
     */
    boolean existsByDoctorIdAndAppointmentDateAndAppointmentTimeAndAppointmentIdNot(
            String doctorId,
            LocalDate appointmentDate,
            LocalTime appointmentTime,
            String appointmentId);
}
