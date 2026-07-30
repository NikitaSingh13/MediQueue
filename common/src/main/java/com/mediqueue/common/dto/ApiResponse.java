package com.mediqueue.common.dto;

import java.time.LocalDateTime;

/**
 * Generic response envelope available to services that need a consistent
 * outcome, message, payload, and timestamp.
 *
 * @param success whether the operation succeeded
 * @param message human-readable outcome
 * @param data response payload, if any
 * @param timestamp time the response was created
 * @param <T> payload type
 */
public record ApiResponse<T>(
        boolean success,
        String message,
        T data,
        LocalDateTime timestamp) {

    /**
     * Creates a successful response envelope.
     *
     * @param message human-readable outcome
     * @param data returned payload
     * @param <T> payload type
     * @return populated success response
     */
    public static <T> ApiResponse<T> success(String message, T data) {
        return new ApiResponse<>(true, message, data, LocalDateTime.now());
    }

    /**
     * Creates a failure response without a payload.
     *
     * @param message human-readable failure reason
     * @param <T> expected payload type
     * @return populated failure response
     */
    public static <T> ApiResponse<T> failure(String message) {
        return new ApiResponse<>(false, message, null, LocalDateTime.now());
    }
}
