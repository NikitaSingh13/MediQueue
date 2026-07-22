package com.mediqueue.triage_service.service.impl;

import com.mediqueue.triage_service.dto.request.CreateTriageRequest;
import com.mediqueue.triage_service.dto.request.UpdateTriageRequest;
import com.mediqueue.triage_service.dto.response.TriageResponse;
import com.mediqueue.triage_service.entity.Triage;
import com.mediqueue.triage_service.enums.Severity;
import com.mediqueue.triage_service.enums.TriageStatus;
import com.mediqueue.triage_service.exception.DuplicateResourceException;
import com.mediqueue.triage_service.exception.ResourceNotFoundException;
import com.mediqueue.triage_service.mapper.TriageMapper;
import com.mediqueue.triage_service.repository.TriageRepository;
import com.mediqueue.triage_service.service.TriageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class TriageServiceImpl implements TriageService {

    private final TriageRepository triageRepository;
    private final TriageMapper triageMapper;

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

    @Override
    public TriageResponse getTriageById(String triageId) {

        log.info("Fetching triage {}", triageId);

        Triage triage = triageRepository.findByTriageId(triageId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Triage not found: " + triageId));

        return triageMapper.toResponse(triage);
    }

    @Override
    public TriageResponse getTriageByPatientId(String patientId) {

        log.info("Fetching triage for patient {}", patientId);

        Triage triage = triageRepository.findByPatientId(patientId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Triage not found for patient: " + patientId));

        return triageMapper.toResponse(triage);
    }

    @Override
    public List<TriageResponse> getAllTriages() {

        log.info("Fetching all triages");

        return triageRepository.findAll()
                .stream()
                .map(triageMapper::toResponse)
                .toList();
    }

    @Override
    public TriageResponse updateTriage(String triageId, UpdateTriageRequest request) {

        log.info("Updating triage {}", triageId);

        Triage triage = triageRepository.findByTriageId(triageId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Triage not found: " + triageId));

        triageMapper.updateEntity(request, triage);

        triage.setPriorityScore(calculatePriority(request.getSeverity()));
        triage.setEstimatedWaitMinutes(calculateEstimatedWaitTime(request.getSeverity()));

        triage = triageRepository.save(triage);

        log.info("Triage {} updated successfully", triageId);

        return triageMapper.toResponse(triage);
    }

    @Override
    public void deleteTriage(String triageId) {

        log.info("Deleting triage {}", triageId);

        Triage triage = triageRepository.findByTriageId(triageId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Triage not found: " + triageId));

        triageRepository.delete(triage);

        log.info("Triage {} deleted successfully", triageId);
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
