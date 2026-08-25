package com.mediqueue.patient_service.repository;

import com.mediqueue.patient_service.entity.Doctor;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DoctorRepository extends JpaRepository<Doctor, Long> {
    Optional<Doctor> findByDoctorId(String doctorId);
    boolean existsByDoctorId(String doctorId);
    boolean existsByEmail(String email);
    List<Doctor> findAllByDepartmentIgnoreCaseAndActiveTrueOrderByDoctorIdAsc(
            String department);
}
