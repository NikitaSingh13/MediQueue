package com.mediqueue.notification_service.service.impl;

import com.mediqueue.notification_service.service.EmailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/**
 * Sends plain-text email through Spring Mail when SMTP is configured.
 * Missing configuration and provider failures are reported as a failed
 * attempt rather than propagated into notification persistence.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class EmailServiceImpl implements EmailService {

    /** Supplies a mail sender only when Spring Boot can configure one. */
    private final ObjectProvider<JavaMailSender> mailSenderProvider;

    /**
     * Sends a plain-text message, returning failure when SMTP is unavailable.
     */
    @Override
    public boolean sendEmail(String recipient,
                             String subject,
                             String message) {

        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();

        if (mailSender == null) {
            log.warn("SMTP is not configured; email to {} was not sent",
                    recipient);
            return false;
        }

        try {
            SimpleMailMessage mailMessage = new SimpleMailMessage();
            mailMessage.setTo(recipient);
            mailMessage.setSubject(subject);
            mailMessage.setText(message);
            mailSender.send(mailMessage);
            return true;
        } catch (RuntimeException exception) {
            log.warn("Email delivery failed for recipient {}: {}",
                    recipient, exception.getMessage());
            return false;
        }
    }
}
