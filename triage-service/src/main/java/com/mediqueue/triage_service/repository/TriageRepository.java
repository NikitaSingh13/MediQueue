package com.mediqueue.triage_service.repository;

import com.mediqueue.triage_service.entity.Triage;
import com.mediqueue.triage_service.enums.TriageStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * Provides Spring Data JPA persistence and queue queries for triage records.
 */
public interface TriageRepository extends JpaRepository<Triage, Long> {

    /**
     * Finds a triage by its public business identifier.
     */
    Optional<Triage> findByTriageId(String triageId);

    /**
     * Finds the single triage associated with a patient.
     */
    Optional<Triage> findByPatientId(String patientId);

    /**
     * Checks the one-triage-per-patient rule.
     */
    boolean existsByPatientId(String patientId);

    /**
     * Counts waiting patients at equal or greater priority to calculate position.
     */
    long countByStatusAndPriorityScoreGreaterThanEqualAndPatientIdNot(
            TriageStatus status,
            Integer priorityScore,
            String patientId);

}
