package com.sellspark.SellsHRMS.greetings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.sellspark.SellsHRMS.notification.dto.EmailRequestDTO;
import com.sellspark.SellsHRMS.notification.enums.DeliveryStatus;
import com.sellspark.SellsHRMS.notification.enums.EmailType;
import com.sellspark.SellsHRMS.notification.exception.InvalidSMTPConfigException;
import com.sellspark.SellsHRMS.notification.factory.MailSenderFactory;
import com.sellspark.SellsHRMS.service.greetings.GreetingDeliveryService.DeliveryOutcome;
import com.sellspark.SellsHRMS.service.greetings.GreetingAssetService;
import com.sellspark.SellsHRMS.service.greetings.GreetingSmtpSender;

@ExtendWith(MockitoExtension.class)
class GreetingSmtpSenderTest {

    @Mock
    private MailSenderFactory mailSenderFactory;
    @Mock
    private GreetingAssetService assetService;

    private GreetingSmtpSender sender;

    @BeforeEach
    void setUp() {
        sender = new GreetingSmtpSender(mailSenderFactory, assetService);
    }

    @Test
    void sendsExplicitlyThroughTenantSmtpAndReportsConfirmedSent() {
        when(mailSenderFactory.sendEmail(any(EmailRequestDTO.class))).thenReturn(DeliveryStatus.SENT);

        GreetingSmtpSender.SmtpSendResult result = sender.send(
                42L, "aarav@example.com", "Aarav Mehta", "Happy Diwali", "<p>Hello</p>", List.of());

        assertEquals(DeliveryOutcome.SENT, result.outcome());
        assertNull(result.failureCode());
        ArgumentCaptor<EmailRequestDTO> request = ArgumentCaptor.forClass(EmailRequestDTO.class);
        verify(mailSenderFactory).sendEmail(request.capture());
        assertSame(EmailType.TENANT, request.getValue().getEmailType());
        assertEquals(42L, request.getValue().getOrgId());
        assertEquals("aarav@example.com", request.getValue().getToEmail());
        assertEquals("Happy Diwali", request.getValue().getSubject());
        assertEquals("<p>Hello</p>", request.getValue().getBody());
    }

    @Test
    void rateLimitedIsDefinitelyNotSent() {
        when(mailSenderFactory.sendEmail(any(EmailRequestDTO.class))).thenReturn(DeliveryStatus.RATE_LIMITED);

        GreetingSmtpSender.SmtpSendResult result = sender.send(
                42L, "aarav@example.com", "Aarav", "Hi", "<p>Hello</p>", List.of());

        assertEquals(DeliveryOutcome.DEFINITELY_NOT_SENT, result.outcome());
        assertEquals("RATE_LIMITED", result.failureCode());
    }

    @Test
    void missingTenantSmtpConfigIsDefinitelyNotSentAndNeverFallsBack() {
        when(mailSenderFactory.sendEmail(any(EmailRequestDTO.class)))
                .thenThrow(new InvalidSMTPConfigException("No active SMTP config"));

        GreetingSmtpSender.SmtpSendResult result = sender.send(
                42L, "aarav@example.com", "Aarav", "Hi", "<p>Hello</p>", List.of());

        assertEquals(DeliveryOutcome.DEFINITELY_NOT_SENT, result.outcome());
        assertEquals("MISSING_SMTP_CONFIG", result.failureCode());
    }

    @Test
    void transportFailureIsAmbiguousBecauseTheMessageMayHaveBeenAccepted() {
        when(mailSenderFactory.sendEmail(any(EmailRequestDTO.class))).thenReturn(DeliveryStatus.FAILED);

        GreetingSmtpSender.SmtpSendResult result = sender.send(
                42L, "aarav@example.com", "Aarav", "Hi", "<p>Hello</p>", List.of());

        assertEquals(DeliveryOutcome.AMBIGUOUS, result.outcome());
        assertEquals("SMTP_TRANSPORT_FAILURE", result.failureCode());
    }

    @Test
    void unexpectedSenderStatusIsAmbiguous() {
        when(mailSenderFactory.sendEmail(any(EmailRequestDTO.class))).thenReturn(DeliveryStatus.RETRYING);

        GreetingSmtpSender.SmtpSendResult result = sender.send(
                42L, "aarav@example.com", "Aarav", "Hi", "<p>Hello</p>", List.of());

        assertEquals(DeliveryOutcome.AMBIGUOUS, result.outcome());
        assertEquals("UNEXPECTED_SENDER_STATUS", result.failureCode());
    }

    @Test
    void unexpectedSenderExceptionIsAmbiguous() {
        when(mailSenderFactory.sendEmail(any(EmailRequestDTO.class)))
                .thenThrow(new IllegalStateException("socket closed"));

        GreetingSmtpSender.SmtpSendResult result = sender.send(
                42L, "aarav@example.com", "Aarav", "Hi", "<p>Hello</p>", List.of());

        assertEquals(DeliveryOutcome.AMBIGUOUS, result.outcome());
        assertEquals("UNEXPECTED_SENDER_FAILURE", result.failureCode());
    }

    @Test
    void missingOrganisationIsDefinitelyNotSentWithoutCallingTheFactory() {
        GreetingSmtpSender.SmtpSendResult result = sender.send(
                null, "aarav@example.com", "Aarav", "Hi", "<p>Hello</p>", List.of());

        assertEquals(DeliveryOutcome.DEFINITELY_NOT_SENT, result.outcome());
        assertEquals("MISSING_ORGANISATION", result.failureCode());
        verify(mailSenderFactory, never()).sendEmail(any(EmailRequestDTO.class));
    }
}
