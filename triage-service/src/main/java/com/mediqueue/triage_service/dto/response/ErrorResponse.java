package com.mediqueue.triage_service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

/**
 * Provides a predictable error body for handled Triage Service failures.
 */
@Getter
@Builder
@AllArgsConstructor
public class ErrorResponse {

    private int status;

    private String error;

    private String message;

    private LocalDateTime timestamp;
}
