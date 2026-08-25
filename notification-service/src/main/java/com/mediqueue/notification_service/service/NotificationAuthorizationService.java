package com.mediqueue.notification_service.service;

import com.mediqueue.notification_service.dto.response.NotificationResponse;
import com.mediqueue.notification_service.exception.AuthorizationException;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/** Reuses gateway identity headers for notification ownership checks. */
@Service
public class NotificationAuthorizationService {
    public void requireAdmin(String roles) {
        if (!hasRole(roles, "ADMIN"))
            throw new AuthorizationException("Administrator access is required.");
    }

    public void requireReadAccess(String userId, String roles,
                                  NotificationResponse notification) {
        if (hasRole(roles, "ADMIN") || hasRole(roles, "PATIENT")
                && userId.equals(notification.getPatientId())) return;
        throw new AuthorizationException("You cannot access this notification.");
    }

    public boolean hasRole(String roles, String expected) {
        return parse(roles).contains(expected);
    }

    private Set<String> parse(String roles) {
        if (roles == null || roles.isBlank()) return Set.of();
        return Arrays.stream(roles.split(",")).map(String::trim)
                .map(String::toUpperCase)
                .map(role -> role.startsWith("ROLE_") ? role.substring(5) : role)
                .collect(Collectors.toUnmodifiableSet());
    }
}
