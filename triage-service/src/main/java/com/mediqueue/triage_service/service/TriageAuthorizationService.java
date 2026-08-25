package com.mediqueue.triage_service.service;

import com.mediqueue.triage_service.dto.response.TriageResponse;
import com.mediqueue.triage_service.exception.AuthorizationException;
import com.mediqueue.triage_service.enums.TriageStatus;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/** Applies role and ownership rules to public Triage Service operations. */
@Service
public class TriageAuthorizationService {

    public void requireAdmin(String roles) {
        if (!hasRole(roles, "ADMIN")) {
            throw new AuthorizationException(
                    "Administrator access is required.");
        }
    }

    public void requireTriageAccess(
            String userId, String roles, TriageResponse triage) {
        if (hasRole(roles, "ADMIN")) {
            return;
        }
        if (hasRole(roles, "PATIENT")
                && userId.equals(triage.getPatientId())) {
            return;
        }
        if (hasRole(roles, "DOCTOR")
                && userId.equals(triage.getAssignedDoctor())) {
            return;
        }
        throw new AuthorizationException(
                "You cannot access this triage resource.");
    }

    public boolean hasRole(String roles, String expectedRole) {
        return parseRoles(roles).contains(expectedRole);
    }

    /** Applies the existing role/ownership model to queue state changes. */
    public void requireQueueStateChange(String userId, String roles,
                                        TriageResponse triage,
                                        TriageStatus requestedStatus) {
        if (hasRole(roles, "ADMIN")) {
            return;
        }
        if (hasRole(roles, "DOCTOR")
                && userId.equals(triage.getAssignedDoctor())
                && (requestedStatus == TriageStatus.IN_PROGRESS
                || requestedStatus == TriageStatus.COMPLETED)) {
            return;
        }
        if (hasRole(roles, "PATIENT")
                && userId.equals(triage.getPatientId())
                && requestedStatus == TriageStatus.CANCELLED) {
            return;
        }
        throw new AuthorizationException(
                "You cannot change this triage queue state.");
    }

    private Set<String> parseRoles(String roles) {
        if (roles == null || roles.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(roles.split(","))
                .map(String::trim)
                .map(String::toUpperCase)
                .map(role -> role.startsWith("ROLE_")
                        ? role.substring(5) : role)
                .collect(Collectors.toUnmodifiableSet());
    }
}
