package com.mediqueue.notification_service.service;

/**
 * Isolates email delivery from notification persistence so SMTP failures do
 * not prevent a notification record from being stored.
 */
public interface EmailService {

    /**
     * Attempts to send one email using the configured mail provider.
     *
     * @return {@code true} when the mail provider accepted the message
     */
    boolean sendEmail(String recipient, String subject, String message);
}
