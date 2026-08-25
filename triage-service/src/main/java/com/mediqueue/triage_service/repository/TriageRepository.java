package com.mediqueue.triage_service.repository;

import com.mediqueue.triage_service.entity.Triage;
import com.mediqueue.triage_service.enums.TriageStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.Optional;
import java.util.List;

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

    /** Returns triages assigned to one doctor. */
    List<Triage> findAllByAssignedDoctor(String assignedDoctor);

    /**
     * Returns one department's active queue in its canonical deterministic order:
     * higher priority first, then FIFO, with the primary key as a final tie-breaker.
     */
    List<Triage> findAllByDepartmentIgnoreCaseAndStatusInOrderByPriorityScoreDescCreatedAtAscIdAsc(
            String department, Collection<TriageStatus> statuses);

}
