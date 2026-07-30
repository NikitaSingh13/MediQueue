package com.mediqueue.patient_service.client;

import com.mediqueue.patient_service.client.dto.TriageAssessmentRequest;
import com.mediqueue.patient_service.client.dto.TriageAssessmentResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Declares the synchronous HTTP contract from Patient Service to Triage Service.
 *
 * Interview Note: OpenFeign turns this interface into an HTTP client and
 * resolves {@code triage-service} through Eureka instead of a fixed host.
 */
@FeignClient(name = "triage-service", path = "/internal/v1/triages")
public interface TriageClient {

    /**
     * Requests an AI-based assessment before an appointment is persisted.
     *
     * @param request patient symptoms and appointment context
     * @return triage information used in the appointment response
     */
    @PostMapping("/assessments")
    TriageAssessmentResponse assessAppointment(
            @RequestBody TriageAssessmentRequest request);
}
