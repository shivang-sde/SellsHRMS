package com.sellspark.SellsHRMS.greetings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateAudience;
import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateDefault;
import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateMode;
import com.sellspark.SellsHRMS.repository.EmployeeRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingDeliveryRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingOccurrenceRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingTemplateAttachmentRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingTemplateDefaultRepository;
import com.sellspark.SellsHRMS.service.greetings.GreetingDeliveryProperties;
import com.sellspark.SellsHRMS.service.greetings.GreetingDeliveryService;
import com.sellspark.SellsHRMS.service.greetings.GreetingDeliveryService.DeliveryOutcome;
import com.sellspark.SellsHRMS.service.greetings.GreetingDeliveryService.GreetingDeliveryClaimData;
import com.sellspark.SellsHRMS.service.greetings.GreetingDeliveryWorker;
import com.sellspark.SellsHRMS.service.greetings.GreetingTemplateRenderer;
import com.sellspark.SellsHRMS.service.greetings.GreetingSmtpSender;
import com.sellspark.SellsHRMS.service.greetings.GreetingSmtpSender.SmtpSendResult;

@ExtendWith(MockitoExtension.class)
class GreetingDeliveryWorkerTest {

    private static final Long ORG_ID = 42L;
    private static final Long DELIVERY_ID = 10L;
    private static final Long EMPLOYEE_ID = 100L;
    private static final Long TEMPLATE_ID = 7L;
    private static final String CLAIM_TOKEN = "claim-token";

    @Mock
    private GreetingDeliveryService deliveryService;
    @Mock
    private GreetingDeliveryRepository deliveryRepository;
    @Mock
    private GreetingOccurrenceRepository occurrenceRepository;
    @Mock
    private EmployeeRepository employeeRepository;
    @Mock
    private GreetingTemplateDefaultRepository templateDefaultRepository;
    @Mock
    private GreetingTemplateAttachmentRepository attachmentRepository;
    @Mock
    private GreetingTemplateRenderer templateRenderer;
    @Mock
    private GreetingSmtpSender smtpSender;

    private GreetingDeliveryProperties properties;
    private GreetingDeliveryWorker worker;

    @BeforeEach
    void setUp() {
        properties = new GreetingDeliveryProperties();
        properties.setEnabled(true);
        properties.setLease(Duration.ofMinutes(5));
        properties.setBatchSize(10);
        properties.setMaxAttempts(3);
        properties.setBackoff(Duration.ofMinutes(5));
        worker = new GreetingDeliveryWorker(properties, deliveryService, deliveryRepository,
                occurrenceRepository, employeeRepository, templateDefaultRepository, attachmentRepository,
                templateRenderer, smtpSender);
    }

    @Test
    void disabledWorkerDoesNotDiscoverClaimOrSend() {
        properties.setEnabled(false);

        assertEquals(0, worker.processDeliveries());

        verifyNoInteractions(deliveryService, deliveryRepository, occurrenceRepository, employeeRepository,
                templateDefaultRepository, templateRenderer, smtpSender);
    }

    @Test
    void disabledSchedulerDoesNotRunTheWorker() {
        worker.scheduledProcess();

        verifyNoInteractions(deliveryService, deliveryRepository, occurrenceRepository, employeeRepository,
                templateDefaultRepository, templateRenderer, smtpSender);
    }

    @Test
    void confirmedSendCompletesTheClaimAsSent() {
        stubEligibleDelivery();
        when(deliveryService.claimForProcessing(ORG_ID, DELIVERY_ID, Duration.ofMinutes(5)))
                .thenReturn(defaultClaim(1));
        stubEmployee("aarav@example.com");
        stubDefaultTemplate(2);
        when(templateRenderer.render(anyString(), anyString(), anyMap()))
                .thenReturn(new GreetingTemplateRenderer.RenderedGreeting("Hello Aarav", "<p>Hello Sellspark</p>"));
        when(smtpSender.send(ORG_ID, "aarav@example.com", "Aarav Mehta", "Hello Aarav", "<p>Hello Sellspark</p>",
                List.of()))
                .thenReturn(new SmtpSendResult(DeliveryOutcome.SENT, null));

        assertEquals(1, worker.processDeliveries());

        verify(deliveryService).complete(ORG_ID, DELIVERY_ID, CLAIM_TOKEN, DeliveryOutcome.SENT, null);
        verify(deliveryService, never()).scheduleRetry(any(), any(), any(), any(), any());
    }

    @Test
    void missingEmailIsDefinitelyNotSentWithoutCallingSmtp() {
        stubEligibleDelivery();
        when(deliveryService.claimForProcessing(ORG_ID, DELIVERY_ID, Duration.ofMinutes(5)))
                .thenReturn(defaultClaim(3));
        stubEmployee(null);

        assertEquals(1, worker.processDeliveries());

        verify(deliveryService).complete(ORG_ID, DELIVERY_ID, CLAIM_TOKEN,
                DeliveryOutcome.DEFINITELY_NOT_SENT, "MISSING_EMAIL");
        verifyNoInteractions(templateDefaultRepository, templateRenderer, smtpSender);
    }

    @Test
    void invalidOfficialEmailIsDefinitelyNotSentWithoutCallingSmtp() {
        stubEligibleDelivery();
        when(deliveryService.claimForProcessing(ORG_ID, DELIVERY_ID, Duration.ofMinutes(5)))
                .thenReturn(defaultClaim(3));
        stubEmployee("not-an-email");

        assertEquals(1, worker.processDeliveries());

        verify(deliveryService).complete(ORG_ID, DELIVERY_ID, CLAIM_TOKEN,
                DeliveryOutcome.DEFINITELY_NOT_SENT, "INVALID_EMAIL");
        verifyNoInteractions(templateDefaultRepository, templateRenderer, smtpSender);
    }

    @Test
    void recipientOutsideTheOccurrenceOrganisationIsFailedWithoutSending() {
        stubEligibleDelivery();
        when(deliveryService.claimForProcessing(ORG_ID, DELIVERY_ID, Duration.ofMinutes(5)))
                .thenReturn(defaultClaim(1));

        assertEquals(1, worker.processDeliveries());

        verify(deliveryService).complete(ORG_ID, DELIVERY_ID, CLAIM_TOKEN,
                DeliveryOutcome.DEFINITELY_NOT_SENT, "RECIPIENT_NOT_AVAILABLE");
        verifyNoInteractions(templateDefaultRepository, templateRenderer, smtpSender);
    }

    @Test
    void definitelyNotSentResultSchedulesABoundedRetryWithBackoff() {
        stubEligibleDelivery();
        when(deliveryService.claimForProcessing(ORG_ID, DELIVERY_ID, Duration.ofMinutes(5)))
                .thenReturn(defaultClaim(1));
        stubEmployee("aarav@example.com");
        stubDefaultTemplate(2);
        when(templateRenderer.render(anyString(), anyString(), anyMap()))
                .thenReturn(new GreetingTemplateRenderer.RenderedGreeting("Hello", "<p>Hello</p>"));
        when(smtpSender.send(any(), anyString(), anyString(), anyString(), anyString(), anyList()))
                .thenReturn(new SmtpSendResult(DeliveryOutcome.DEFINITELY_NOT_SENT, "RATE_LIMITED"));

        LocalDateTime before = LocalDateTime.now();
        assertEquals(1, worker.processDeliveries());

        ArgumentCaptor<LocalDateTime> nextAttempt = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(deliveryService).scheduleRetry(eq(ORG_ID), eq(DELIVERY_ID), eq(CLAIM_TOKEN),
                eq("RATE_LIMITED"), nextAttempt.capture());
        assertTrue(nextAttempt.getValue().isAfter(before.plusMinutes(4)));
        assertTrue(nextAttempt.getValue().isBefore(LocalDateTime.now().plusMinutes(6)));
        verify(deliveryService, never()).complete(any(), any(), any(), any(), any());
    }

    @Test
    void retriesAreTerminalAtTheConfiguredMaximumAttempt() {
        stubEligibleDelivery();
        when(deliveryService.claimForProcessing(ORG_ID, DELIVERY_ID, Duration.ofMinutes(5)))
                .thenReturn(defaultClaim(3));
        stubEmployee("aarav@example.com");
        stubDefaultTemplate(2);
        when(templateRenderer.render(anyString(), anyString(), anyMap()))
                .thenReturn(new GreetingTemplateRenderer.RenderedGreeting("Hello", "<p>Hello</p>"));
        when(smtpSender.send(any(), anyString(), anyString(), anyString(), anyString(), anyList()))
                .thenReturn(new SmtpSendResult(DeliveryOutcome.DEFINITELY_NOT_SENT, "RATE_LIMITED"));

        assertEquals(1, worker.processDeliveries());

        verify(deliveryService).complete(ORG_ID, DELIVERY_ID, CLAIM_TOKEN,
                DeliveryOutcome.DEFINITELY_NOT_SENT, "RATE_LIMITED");
        verify(deliveryService, never()).scheduleRetry(any(), any(), any(), any(), any());
    }

    @Test
    void ambiguousOutcomeIsQuarantinedWithoutRetry() {
        stubEligibleDelivery();
        when(deliveryService.claimForProcessing(ORG_ID, DELIVERY_ID, Duration.ofMinutes(5)))
                .thenReturn(defaultClaim(1));
        stubEmployee("aarav@example.com");
        stubDefaultTemplate(2);
        when(templateRenderer.render(anyString(), anyString(), anyMap()))
                .thenReturn(new GreetingTemplateRenderer.RenderedGreeting("Hello", "<p>Hello</p>"));
        when(smtpSender.send(any(), anyString(), anyString(), anyString(), anyString(), anyList()))
                .thenReturn(new SmtpSendResult(DeliveryOutcome.AMBIGUOUS, "SMTP_TRANSPORT_FAILURE"));

        assertEquals(1, worker.processDeliveries());

        verify(deliveryService).complete(ORG_ID, DELIVERY_ID, CLAIM_TOKEN,
                DeliveryOutcome.AMBIGUOUS, "SMTP_TRANSPORT_FAILURE");
        verify(deliveryService, never()).scheduleRetry(any(), any(), any(), any(), any());
    }

    @Test
    void usesTheSnapshottedDefaultTemplateVersionNotTheNewest() {
        stubEligibleDelivery();
        when(deliveryService.claimForProcessing(ORG_ID, DELIVERY_ID, Duration.ofMinutes(5)))
                .thenReturn(defaultClaim(1));
        stubEmployee("aarav@example.com");
        when(templateDefaultRepository.findByIdAndOccasionKey(TEMPLATE_ID, "CHRISTMAS"))
                .thenReturn(Optional.of(GreetingTemplateDefault.builder()
                        .id(TEMPLATE_ID)
                        .occasionKey("CHRISTMAS")
                        .version(2)
                        .subject("Snapshotted subject")
                        .htmlBody("<p>Snapshotted body</p>")
                        .build()));
        when(templateRenderer.render(anyString(), anyString(), anyMap()))
                .thenReturn(new GreetingTemplateRenderer.RenderedGreeting("Rendered", "<p>Rendered</p>"));
        when(smtpSender.send(any(), anyString(), anyString(), anyString(), anyString(), anyList()))
                .thenReturn(new SmtpSendResult(DeliveryOutcome.SENT, null));

        assertEquals(1, worker.processDeliveries());

        verify(templateDefaultRepository).findByIdAndOccasionKey(TEMPLATE_ID, "CHRISTMAS");
        verify(templateRenderer).render(eq("Snapshotted subject"), eq("<p>Snapshotted body</p>"), anyMap());
    }

    @Test
    void versionMismatchIsDefinitelyNotSentAndNotRendered() {
        stubEligibleDelivery();
        when(deliveryService.claimForProcessing(ORG_ID, DELIVERY_ID, Duration.ofMinutes(5)))
                .thenReturn(defaultClaim(3));
        stubEmployee("aarav@example.com");
        when(templateDefaultRepository.findByIdAndOccasionKey(TEMPLATE_ID, "CHRISTMAS"))
                .thenReturn(Optional.of(GreetingTemplateDefault.builder()
                        .id(TEMPLATE_ID)
                        .occasionKey("CHRISTMAS")
                        .version(9)
                        .subject("Newer")
                        .htmlBody("<p>Newer</p>")
                        .build()));

        assertEquals(1, worker.processDeliveries());

        verify(deliveryService).complete(ORG_ID, DELIVERY_ID, CLAIM_TOKEN,
                DeliveryOutcome.DEFINITELY_NOT_SENT, "TEMPLATE_VERSION_MISMATCH");
        verifyNoInteractions(templateRenderer, smtpSender);
    }

    @Test
    void missingSnapshottedDefaultIsFailedWithoutSending() {
        stubEligibleDelivery();
        when(deliveryService.claimForProcessing(ORG_ID, DELIVERY_ID, Duration.ofMinutes(5)))
                .thenReturn(defaultClaim(1));
        stubEmployee("aarav@example.com");

        assertEquals(1, worker.processDeliveries());

        verify(deliveryService).complete(ORG_ID, DELIVERY_ID, CLAIM_TOKEN,
                DeliveryOutcome.DEFINITELY_NOT_SENT, "TEMPLATE_DEFAULT_MISSING");
        verifyNoInteractions(templateRenderer, smtpSender);
    }

    @Test
    void customTemplateUsesOnlyTheSavedSnapshots() {
        stubEligibleDelivery();
        when(deliveryService.claimForProcessing(ORG_ID, DELIVERY_ID, Duration.ofMinutes(5)))
                .thenReturn(new GreetingDeliveryClaimData(DELIVERY_ID, CLAIM_TOKEN, EMPLOYEE_ID,
                        GreetingTemplateMode.CUSTOM, "Saved {{employeeName}}", "<p>Saved {{organisationName}}</p>",
                        null, null, GreetingTemplateAudience.PERSONAL, null, "CHRISTMAS", "Sellspark", "Christmas", "hr@sellspark.test", "UTC", 1));
        stubEmployee("aarav@example.com");
        when(templateRenderer.render(anyString(), anyString(), anyMap()))
                .thenReturn(new GreetingTemplateRenderer.RenderedGreeting("Rendered", "<p>Rendered</p>"));
        when(smtpSender.send(any(), anyString(), anyString(), anyString(), anyString(), anyList()))
                .thenReturn(new SmtpSendResult(DeliveryOutcome.SENT, null));

        assertEquals(1, worker.processDeliveries());

        verify(templateRenderer).render(eq("Saved {{employeeName}}"),
                eq("<p>Saved {{organisationName}}</p>"), anyMap());
        verifyNoInteractions(templateDefaultRepository);
    }

    @Test
    void passesEmployeeAndOrganisationPlaceholders() {
        stubEligibleDelivery();
        when(deliveryService.claimForProcessing(ORG_ID, DELIVERY_ID, Duration.ofMinutes(5)))
                .thenReturn(defaultClaim(1));
        stubEmployee("aarav@example.com");
        stubDefaultTemplate(2);
        when(templateRenderer.render(anyString(), anyString(), anyMap()))
                .thenReturn(new GreetingTemplateRenderer.RenderedGreeting("Rendered", "<p>Rendered</p>"));
        when(smtpSender.send(any(), anyString(), anyString(), anyString(), anyString(), anyList()))
                .thenReturn(new SmtpSendResult(DeliveryOutcome.SENT, null));

        assertEquals(1, worker.processDeliveries());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, String>> values = ArgumentCaptor.forClass(Map.class);
        verify(templateRenderer).render(anyString(), anyString(), values.capture());
        assertEquals("Aarav Mehta", values.getValue().get("employeeName"));
        assertEquals("Sellspark", values.getValue().get("organisationName"));
        assertEquals("Christmas", values.getValue().get("occasionName"));
        assertEquals(String.valueOf(java.time.Year.now().getValue()), values.getValue().get("currentYear"));
        assertEquals("aarav@example.com", values.getValue().get("employeeEmail"));
        assertEquals("E-100", values.getValue().get("employeeCode"));
    }

    @Test
    void renderingFailureIsPersistedAndNeverSentOrRetried() {
        stubEligibleDelivery();
        when(deliveryService.claimForProcessing(ORG_ID, DELIVERY_ID, Duration.ofMinutes(5)))
                .thenReturn(defaultClaim(1));
        stubEmployee("aarav@example.com");
        stubDefaultTemplate(2);
        when(templateRenderer.render(anyString(), anyString(), anyMap()))
                .thenThrow(new IllegalArgumentException("Invalid template"));

        assertEquals(1, worker.processDeliveries());

        verify(deliveryService).complete(ORG_ID, DELIVERY_ID, CLAIM_TOKEN,
                DeliveryOutcome.DEFINITELY_NOT_SENT, "TEMPLATE_RENDER_FAILED");
        verify(deliveryService, never()).scheduleRetry(any(), any(), any(), any(), any());
        verifyNoInteractions(smtpSender);
    }

    @Test
    void unresolvedRenderedTokensArePersistedAndNeverSent() {
        stubEligibleDelivery();
        when(deliveryService.claimForProcessing(ORG_ID, DELIVERY_ID, Duration.ofMinutes(5)))
                .thenReturn(defaultClaim(1));
        stubEmployee("aarav@example.com");
        stubDefaultTemplate(2);
        when(templateRenderer.render(anyString(), anyString(), anyMap()))
                .thenReturn(new GreetingTemplateRenderer.RenderedGreeting(
                        "Hello {{employeeName}}", "<p>Hello</p>"));
        when(templateRenderer.hasUnresolvedPlaceholders("Hello {{employeeName}}", "<p>Hello</p>"))
                .thenReturn(true);

        assertEquals(1, worker.processDeliveries());

        verify(deliveryService).complete(ORG_ID, DELIVERY_ID, CLAIM_TOKEN,
                DeliveryOutcome.DEFINITELY_NOT_SENT, "TEMPLATE_RENDER_FAILED");
        verifyNoInteractions(smtpSender);
    }

    @Test
    void aDeliveryThatCannotBeClaimedIsNotCountedOrSent() {
        stubEligibleDelivery();
        when(deliveryService.claimForProcessing(ORG_ID, DELIVERY_ID, Duration.ofMinutes(5)))
                .thenReturn(null);

        assertEquals(0, worker.processDeliveries());

        verifyNoInteractions(employeeRepository, templateDefaultRepository, templateRenderer, smtpSender);
    }

    @Test
    void expiredLeasesAreRecoveredBeforeDiscovery() {
        when(deliveryService.recoverExpiredLeases(any(LocalDateTime.class))).thenReturn(2);
        when(deliveryRepository.findEligibleForClaimRefs(anyCollection(), anyCollection(),
                any(LocalDateTime.class), any(LocalDateTime.class), any(Pageable.class))).thenReturn(List.of());

        assertEquals(0, worker.processDeliveries());

        verify(deliveryService).recoverExpiredLeases(any(LocalDateTime.class));
    }

    private void stubEligibleDelivery() {
        when(deliveryService.recoverExpiredLeases(any(LocalDateTime.class))).thenReturn(0);
        when(deliveryRepository.findEligibleForClaimRefs(anyCollection(), anyCollection(),
                any(LocalDateTime.class), any(LocalDateTime.class), any(Pageable.class)))
                .thenReturn(List.<Object[]>of(new Object[] { ORG_ID, DELIVERY_ID }));
    }

    private void stubEmployee(String email) {
        when(employeeRepository.findWithGreetingDetailsByIdAndOrganisationId(EMPLOYEE_ID, ORG_ID))
                .thenReturn(Optional.of(Employee.builder()
                .id(EMPLOYEE_ID)
                .organisation(Organisation.builder()
                        .id(ORG_ID)
                        .name("Sellspark")
                        .contactEmail("hr@sellspark.test")
                        .timeZone("UTC")
                        .build())
                .employeeCode("E-100")
                .firstName("Aarav")
                .lastName("Mehta")
                .email(email)
                .build()));
    }

    private void stubDefaultTemplate(int version) {
        when(templateDefaultRepository.findByIdAndOccasionKey(TEMPLATE_ID, "CHRISTMAS"))
                .thenReturn(Optional.of(GreetingTemplateDefault.builder()
                        .id(TEMPLATE_ID)
                        .occasionKey("CHRISTMAS")
                        .version(version)
                        .subject("Hello {{employeeName}}")
                        .htmlBody("<p>Hello {{organisationName}}</p>")
                        .build()));
    }

    private GreetingDeliveryClaimData defaultClaim(int attemptCount) {
        return new GreetingDeliveryClaimData(DELIVERY_ID, CLAIM_TOKEN, EMPLOYEE_ID,
                GreetingTemplateMode.DEFAULT, null, null, TEMPLATE_ID, 2,
                GreetingTemplateAudience.PERSONAL, null, "CHRISTMAS", "Sellspark", "Christmas", "hr@sellspark.test", "UTC", attemptCount);
    }
}
