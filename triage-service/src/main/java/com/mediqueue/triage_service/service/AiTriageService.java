package com.mediqueue.triage_service.service;

import com.mediqueue.triage_service.dto.request.AppointmentTriageRequest;
import com.mediqueue.triage_service.dto.response.AiTriageAssessment;

/**
 * Abstracts the AI provider so triage business logic does not depend on a
 * provider-specific HTTP API.
 */
public interface AiTriageService {

    /**
     * Produces structured clinical priority guidance from appointment context.
     */
    AiTriageAssessment assess(AppointmentTriageRequest request);
}
