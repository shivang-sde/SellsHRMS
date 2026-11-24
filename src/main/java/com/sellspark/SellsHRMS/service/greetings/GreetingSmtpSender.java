package com.sellspark.SellsHRMS.service.greetings;

import org.springframework.stereotype.Service;

import com.sellspark.SellsHRMS.notification.dto.EmailRequestDTO;
import com.sellspark.SellsHRMS.notification.enums.DeliveryStatus;
import com.sellspark.SellsHRMS.notification.enums.EmailType;
import com.sellspark.SellsHRMS.notification.exception.InvalidSMTPConfigException;
import com.sellspark.SellsHRMS.notification.factory.MailSenderFactory;
import com.sellspark.SellsHRMS.service.greetings.GreetingDeliveryService.DeliveryOutcome;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Sends greeting deliveries exclusively through the organisation's tenant SMTP.
 * Never falls back to platform SMTP. Maps sender outcomes to delivery outcomes
 * used by the worker for state transitions.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GreetingSmtpSender {

    private final MailSenderFactory mailSenderFactory;

    /**
     * Outcome of a single SMTP send attempt, including the failure code to persist.
     */
    public record SmtpSendResult(GreetingDeliveryService.DeliveryOutcome outcome, String failureCode) {
    }

    public SmtpSendResult send(Long orgId, String toEmail, String toName, String subject, String htmlBody) {
        if (orgId == null) {
            return new SmtpSendResult(DeliveryOutcome.DEFINITELY_NOT_SENT, "MISSING_ORGANISATION");
        }

        EmailRequestDTO request = EmailRequestDTO.builder()
                .orgId(orgId)
                .eventCode("EMPLOYEE_GREETING")
                .toEmail(toEmail)
                .toName(toName)
                .subject(subject)
                .body(htmlBody)
                .emailType(EmailType.TENANT)
                .build();

        try {
            DeliveryStatus status = mailSenderFactory.sendEmail(request);
            return switch (status) {
                case SENT -> new SmtpSendResult(DeliveryOutcome.SENT, null);
                case RATE_LIMITED -> new SmtpSendResult(DeliveryOutcome.DEFINITELY_NOT_SENT, "RATE_LIMITED");
                case FAILED -> new SmtpSendResult(DeliveryOutcome.AMBIGUOUS, "SMTP_TRANSPORT_FAILURE");
                case PENDING, RETRYING ->
                    new SmtpSendResult(DeliveryOutcome.AMBIGUOUS, "UNEXPECTED_SENDER_STATUS");
            };
        } catch (InvalidSMTPConfigException exception) {
            // Missing, inactive, or invalid organisation SMTP config. Definitely not sent.
            // Never fall back to platform SMTP.
            return new SmtpSendResult(DeliveryOutcome.DEFINITELY_NOT_SENT, "MISSING_SMTP_CONFIG");
        } catch (Exception exception) {
            // Any other sender failure: ambiguous outcome, manual review required.
            log.warn("Greeting SMTP send failed for org {} to {}: {}", orgId, mask(toEmail),
                    sanitize(exception.getMessage()));
            return new SmtpSendResult(DeliveryOutcome.AMBIGUOUS, "UNEXPECTED_SENDER_FAILURE");
        }
    }

    private static String mask(String email) {
        if (email == null || !email.contains("@")) {
            return email;
        }
        String[] parts = email.split("@", 2);
        if (parts[0].length() <= 2) {
            return email;
        }
        return parts[0].charAt(0) + "***@" + parts[1];
    }

    private static String sanitize(String message) {
        if (message == null) {
            return null;
        }
        return message.replaceAll("(password|secret|key)[\"']?\\s*[:=]\\s*[^,\\s]+", "$1=***");
    }
}
