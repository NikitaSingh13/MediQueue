package com.mediqueue.triage_service.service.impl;

import com.mediqueue.triage_service.dto.request.AppointmentTriageRequest;
import com.mediqueue.triage_service.dto.response.AiTriageAssessment;
import com.mediqueue.triage_service.service.AiTriageService;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

/**
 * Implements AI assessment with Spring AI's provider-neutral {@link ChatClient}.
 *
 * Interview Note: using Spring AI instead of direct Groq HTTP calls allows the
 * provider or model to be replaced mostly through configuration.
 */
@Service
public class SpringAiTriageServiceImpl implements AiTriageService {

    private static final String SYSTEM_PROMPT = """
            You assist a hospital triage workflow.
            Assess only the symptoms supplied by the patient.
            Return a priority of LOW, MEDIUM, HIGH, or CRITICAL,
            an estimated wait time in whole minutes between 0 and 240,
            and a concise recommended hospital department.
            Treat potentially life-threatening symptoms as CRITICAL.
            Do not provide diagnosis, treatment, or additional commentary.
            """;

    /** Executes structured prompts using the configured Groq-compatible model. */
    private final ChatClient chatClient;

    /**
     * Builds one reusable client with safety and output expectations in its
     * default system prompt.
     */
    public SpringAiTriageServiceImpl(ChatClient.Builder builder) {
        this.chatClient = builder
                .defaultSystem(SYSTEM_PROMPT)
                .build();
    }

    /**
     * Sends appointment context to the model and maps structured output to a DTO.
     */
    @Override
    public AiTriageAssessment assess(
            AppointmentTriageRequest request) {

        return chatClient.prompt()
                .user(user -> user.text("""
                                Symptoms: {symptoms}
                                Appointment date: {appointmentDate}
                                Appointment time: {appointmentTime}
                                Doctor ID: {doctorId}
                                """)
                        .param("symptoms", request.getSymptoms())
                        .param("appointmentDate",
                                request.getAppointmentDate().toString())
                        .param("appointmentTime",
                                request.getAppointmentTime().toString())
                        .param("doctorId", request.getDoctorId()))
                .call()
                .entity(AiTriageAssessment.class);
    }
}
