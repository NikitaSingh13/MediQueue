package com.mediqueue.triage_service.service.impl;

import com.mediqueue.triage_service.dto.request.AppointmentTriageRequest;
import com.mediqueue.triage_service.dto.request.CreateTriageRequest;
import com.mediqueue.triage_service.dto.request.UpdateTriageRequest;
import com.mediqueue.triage_service.dto.response.AiTriageAssessment;
import com.mediqueue.triage_service.dto.response.AppointmentTriageResponse;
import com.mediqueue.triage_service.dto.response.TriageResponse;
import com.mediqueue.triage_service.dto.response.QueueEntryResponse;
import com.mediqueue.triage_service.dto.response.QueuePositionResponse;
import com.mediqueue.triage_service.entity.Triage;
import com.mediqueue.triage_service.enums.Severity;
import com.mediqueue.triage_service.enums.TriageStatus;
import com.mediqueue.triage_service.exception.DuplicateResourceException;
import com.mediqueue.triage_service.exception.ResourceNotFoundException;
import com.mediqueue.triage_service.exception.InvalidTriageTransitionException;
import com.mediqueue.triage_service.mapper.TriageMapper;
import com.mediqueue.triage_service.repository.TriageRepository;
import com.mediqueue.triage_service.service.TriageService;
import com.mediqueue.triage_service.service.AiTriageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

/**
 * Implements manual triage CRUD, AI appointment assessment, and queue ordering.
 *
 * {@code @Transactional} keeps each Triage Service operation atomic in
 * {@code triage_db}, independently of Patient Service transactions.
 */
@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class TriageServiceImpl implements TriageService {

    private static final Set<TriageStatus> ACTIVE_STATUSES =
            Set.of(TriageStatus.WAITING, TriageStatus.IN_PROGRESS);

    /** Persists triage state and performs queue-count queries. */
    private final TriageRepository triageRepository;
    /** Converts between triage DTOs and entities. */
    private final TriageMapper triageMapper;
    /** Obtains provider-neutral structured AI assessments. */
    private final AiTriageService aiTriageService;

    /**
     * Creates a manual triage and derives priority and wait from severity.
     */
    @Override
    public TriageResponse createTriage(CreateTriageRequest request) {

        log.info("Creating triage for patient {}", request.getPatientId());

        validateDuplicateTriage(request.getPatientId());

        Triage triage = triageMapper.toEntity(request);

        triage.setStatus(TriageStatus.WAITING);
        triage.setPriorityScore(calculatePriority(request.getSeverity()));
        triage.setEstimatedWaitMinutes(calculateEstimatedWaitTime(request.getSeverity()));

        triage = triageRepository.save(triage);

        triage.setTriageId(generateTriageId(triage.getId()));

        triage = triageRepository.save(triage);

        log.info("Triage created successfully with Triage ID {}",
                triage.getTriageId());

        return triageMapper.toResponse(triage);
    }

    /**
     * Retrieves a triage by its public business identifier.
     */
    @Override
    public TriageResponse getTriageById(String triageId) {

        log.info("Fetching triage {}", triageId);

        Triage triage = triageRepository.findByTriageId(triageId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Triage not found: " + triageId));

        return triageMapper.toResponse(triage);
    }

    /**
     * Retrieves the one triage record maintained for a patient.
     */
    @Override
    public TriageResponse getTriageByPatientId(String patientId) {

        log.info("Fetching triage for patient {}", patientId);

        Triage triage = triageRepository.findByPatientId(patientId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Triage not found for patient: " + patientId));

        return triageMapper.toResponse(triage);
    }

    /**
     * Retrieves every triage record.
     */
    @Override
    public List<TriageResponse> getAllTriages() {

        log.info("Fetching all triages");

        return triageRepository.findAll()
                .stream()
                .map(triageMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<TriageResponse> getTriagesByDoctorId(String doctorId) {
        return triageRepository.findAllByAssignedDoctor(doctorId)
                .stream()
                .map(triageMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<QueueEntryResponse> getActiveQueue(String department) {
        List<Triage> queue = loadActiveQueue(department);
        return java.util.stream.IntStream.range(0, queue.size())
                .mapToObj(index -> toQueueEntry(queue.get(index), index + 1))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public QueuePositionResponse getQueuePosition(String patientId) {
        Triage triage = triageRepository.findByPatientId(patientId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Triage not found for patient: " + patientId));
        Integer position = ACTIVE_STATUSES.contains(triage.getStatus())
                ? findPosition(loadActiveQueue(triage.getDepartment()), triage)
                : null;
        return QueuePositionResponse.builder()
                .triageId(triage.getTriageId())
                .patientId(triage.getPatientId())
                .department(triage.getDepartment())
                .status(triage.getStatus())
                .active(position != null)
                .queuePosition(position)
                .priorityScore(triage.getPriorityScore())
                .estimatedWaitMinutes(triage.getEstimatedWaitMinutes())
                .build();
    }

    @Override
    public TriageResponse updateStatus(String triageId, TriageStatus status) {
        Triage triage = findTriage(triageId);
        validateTransition(triage.getStatus(), status);
        triage.setStatus(status);
        return triageMapper.toResponse(triageRepository.save(triage));
    }

    @Override
    public void assignDoctor(String patientId, String doctorId) {
        Triage triage = triageRepository.findByPatientId(patientId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Triage not found for patient: " + patientId));
        triage.setAssignedDoctor(doctorId);
        triageRepository.save(triage);
    }

    /**
     * Updates triage state and recalculates severity-derived values.
     */
    @Override
    public TriageResponse updateTriage(String triageId, UpdateTriageRequest request) {

        log.info("Updating triage {}", triageId);

        Triage triage = triageRepository.findByTriageId(triageId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Triage not found: " + triageId));

        validateTransition(triage.getStatus(), request.getStatus());
        triageMapper.updateEntity(request, triage);

        triage.setPriorityScore(calculatePriority(request.getSeverity()));
        triage.setEstimatedWaitMinutes(calculateEstimatedWaitTime(request.getSeverity()));

        triage = triageRepository.save(triage);

        log.info("Triage {} updated successfully", triageId);

        return triageMapper.toResponse(triage);
    }

    /**
     * Permanently removes an existing triage record.
     */
    @Override
    public void deleteTriage(String triageId) {

        log.info("Deleting triage {}", triageId);

        Triage triage = triageRepository.findByTriageId(triageId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Triage not found: " + triageId));

        triageRepository.delete(triage);

        log.info("Triage {} deleted successfully", triageId);
    }

    /**
     * Validates an AI assessment, calculates queue position, and upserts the
     * patient's triage before returning the result to Patient Service.
     */
    @Override
    public AppointmentTriageResponse assessAppointment(
            AppointmentTriageRequest request) {

        log.info("Assessing appointment symptoms for patient {}",
                request.getPatientId());

        AiTriageAssessment assessment =
                aiTriageService.assess(request);
        validateAssessment(assessment);

        Severity severity = parseSeverity(assessment.getPriority());
        int priorityScore = calculatePriority(severity);
        Triage triage = triageRepository
                .findByPatientId(request.getPatientId())
                .orElseGet(() -> Triage.builder()
                        .patientId(request.getPatientId())
                        .build());

        triage.setSeverity(severity);
        triage.setStatus(TriageStatus.WAITING);
        triage.setPriorityScore(priorityScore);
        triage.setEstimatedWaitMinutes(
                assessment.getEstimatedWaitTime());
        triage.setSymptoms(request.getSymptoms());
        triage.setAssignedDoctor(request.getDoctorId());
        triage.setDepartment(
                assessment.getRecommendedDepartment().trim());

        triage = triageRepository.save(triage);

        if (triage.getTriageId() == null) {
            triage.setTriageId(generateTriageId(triage.getId()));
        }

        triageRepository.saveAndFlush(triage);
        int queuePosition = findPosition(
                loadActiveQueue(triage.getDepartment()), triage);

        return AppointmentTriageResponse.builder()
                .priority(severity.name())
                .estimatedWaitTime(
                        assessment.getEstimatedWaitTime())
                .recommendedDepartment(
                        assessment.getRecommendedDepartment().trim())
                .queuePosition(queuePosition)
                .build();
    }

    private Triage findTriage(String triageId) {
        return triageRepository.findByTriageId(triageId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Triage not found: " + triageId));
    }

    private List<Triage> loadActiveQueue(String department) {
        return triageRepository
                .findAllByDepartmentIgnoreCaseAndStatusInOrderByPriorityScoreDescCreatedAtAscIdAsc(
                        department.trim(), ACTIVE_STATUSES);
    }

    private int findPosition(List<Triage> queue, Triage target) {
        for (int index = 0; index < queue.size(); index++) {
            if (queue.get(index).getId().equals(target.getId())) {
                return index + 1;
            }
        }
        throw new IllegalStateException("Active triage is missing from its queue");
    }

    private QueueEntryResponse toQueueEntry(Triage triage, int position) {
        return QueueEntryResponse.builder()
                .position(position)
                .triageId(triage.getTriageId())
                .patientId(triage.getPatientId())
                .severity(triage.getSeverity())
                .status(triage.getStatus())
                .priorityScore(triage.getPriorityScore())
                .estimatedWaitMinutes(triage.getEstimatedWaitMinutes())
                .department(triage.getDepartment())
                .assignedDoctor(triage.getAssignedDoctor())
                .createdAt(triage.getCreatedAt())
                .build();
    }

    private void validateTransition(TriageStatus current, TriageStatus requested) {
        if (current == requested) {
            return;
        }
        boolean valid = current == TriageStatus.WAITING
                && (requested == TriageStatus.IN_PROGRESS
                || requested == TriageStatus.CANCELLED)
                || current == TriageStatus.IN_PROGRESS
                && requested == TriageStatus.COMPLETED;
        if (!valid) {
            throw new InvalidTriageTransitionException(
                    "Invalid triage status transition: " + current + " -> " + requested);
        }
    }

    private void validateDuplicateTriage(String patientId) {

        if (triageRepository.existsByPatientId(patientId)) {
            throw new DuplicateResourceException(
                    "Triage already exists for patient: " + patientId);
        }
    }

    private String generateTriageId(Long id) {
        return String.format("TRI-%06d", id);
    }

    private Severity parseSeverity(String priority) {
        try {
            return Severity.valueOf(priority.trim().toUpperCase());
        } catch (Exception exception) {
            throw new IllegalStateException(
                    "AI returned an unsupported triage priority");
        }
    }

    private void validateAssessment(AiTriageAssessment assessment) {
        if (assessment == null
                || assessment.getPriority() == null
                || assessment.getEstimatedWaitTime() == null
                || assessment.getEstimatedWaitTime() < 0
                || assessment.getEstimatedWaitTime() > 240
                || assessment.getRecommendedDepartment() == null
                || assessment.getRecommendedDepartment().isBlank()) {
            throw new IllegalStateException(
                    "AI returned an invalid triage assessment");
        }
    }

    private Integer calculatePriority(Severity severity) {
        return switch (severity) {
            case LOW -> 25;
            case MEDIUM -> 50;
            case HIGH -> 75;
            case CRITICAL -> 100;
        };
    }

    private Integer calculateEstimatedWaitTime(Severity severity) {
        return switch (severity) {
            case LOW -> 60;
            case MEDIUM -> 30;
            case HIGH -> 15;
            case CRITICAL -> 5;
        };
    }
}
