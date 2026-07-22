package com.mediqueue.triage_service.service;

import com.mediqueue.triage_service.dto.request.CreateTriageRequest;
import com.mediqueue.triage_service.dto.request.UpdateTriageRequest;
import com.mediqueue.triage_service.dto.response.TriageResponse;

import java.util.List;

public interface TriageService {

    TriageResponse createTriage(CreateTriageRequest request);

    TriageResponse getTriageById(String triageId);

    TriageResponse getTriageByPatientId(String patientId);

    List<TriageResponse> getAllTriages();

    TriageResponse updateTriage(String triageId, UpdateTriageRequest request);

    void deleteTriage(String triageId);
}