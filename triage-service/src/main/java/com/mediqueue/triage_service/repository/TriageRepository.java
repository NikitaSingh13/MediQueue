package com.mediqueue.triage_service.repository;

import com.mediqueue.triage_service.entity.Triage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TriageRepository extends JpaRepository<Triage, Long> {

    Optional<Triage> findByTriageId(String triageId);

    Optional<Triage> findByPatientId(String patientId);

    boolean existsByPatientId(String patientId);

}
