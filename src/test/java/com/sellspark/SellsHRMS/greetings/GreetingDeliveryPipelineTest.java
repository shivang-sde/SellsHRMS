package com.sellspark.SellsHRMS.greetings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.Year;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.User;
import com.sellspark.SellsHRMS.entity.greetings.GreetingDelivery;
import com.sellspark.SellsHRMS.entity.greetings.GreetingDeliveryStatus;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccasion;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccasionCatalog;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccurrence;
import com.sellspark.SellsHRMS.entity.greetings.GreetingRecurrenceType;
import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateAudience;
import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateDefault;
import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateMode;
import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateOverride;
import com.sellspark.SellsHRMS.exception.greetings.GreetingNotFoundException;
import com.sellspark.SellsHRMS.notification.util.AesEncryptionUtil;
import com.sellspark.SellsHRMS.repository.EmployeeRepository;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.repository.UserRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingDeliveryRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingOccasionCatalogRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingOccasionRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingOccurrenceRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingTemplateDefaultRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingTemplateOverrideRepository;
import com.sellspark.SellsHRMS.service.greetings.GreetingDeliveryPreparation;
import com.sellspark.SellsHRMS.service.greetings.GreetingDeliveryProperties;
import com.sellspark.SellsHRMS.service.greetings.GreetingDeliveryService;
import com.sellspark.SellsHRMS.service.greetings.GreetingDeliveryService.DeliveryOutcome;
import com.sellspark.SellsHRMS.service.greetings.GreetingDeliveryService.GreetingDeliveryClaim;
import com.sellspark.SellsHRMS.service.greetings.GreetingDeliveryWorker;
import com.sellspark.SellsHRMS.service.greetings.GreetingDeliveryWriter;
import com.sellspark.SellsHRMS.service.greetings.GreetingOrganisationContextService;
import com.sellspark.SellsHRMS.service.greetings.GreetingRecipientResolution;
import com.sellspark.SellsHRMS.service.greetings.GreetingRecipientResolver;
import com.sellspark.SellsHRMS.service.greetings.GreetingTemplateRenderer;
import com.sellspark.SellsHRMS.service.greetings.GreetingTemplateService;
import com.sellspark.SellsHRMS.service.greetings.GreetingSmtpSender;
import com.sellspark.SellsHRMS.service.greetings.GreetingSmtpSender.SmtpSendResult;

@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:greetingpipeline;MODE=MySQL;NON_KEYWORDS=MONTH,YEAR;DB_CLOSE_DELAY=-1"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({
        AesEncryptionUtil.class,
        GreetingRecipientResolver.class,
        GreetingTemplateRenderer.class,
        GreetingTemplateService.class,
        GreetingOrganisationContextService.class,
        GreetingDeliveryWriter.class,
        GreetingDeliveryService.class,
        GreetingDeliveryProperties.class,
        GreetingDeliveryWorker.class
})
class GreetingDeliveryPipelineTest {

    @Autowired
    private GreetingRecipientResolver recipientResolver;
    @Autowired
    private GreetingDeliveryService deliveryService;
    @Autowired
    private GreetingDeliveryProperties deliveryProperties;
    @Autowired
    private GreetingDeliveryWorker deliveryWorker;
    @MockBean
    private GreetingSmtpSender smtpSender;
    @Autowired
    private GreetingTemplateService templateService;
    @Autowired
    private OrganisationRepository organisationRepository;
    @Autowired
    private EmployeeRepository employeeRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private GreetingOccasionRepository occasionRepository;
    @Autowired
    private GreetingOccasionCatalogRepository catalogRepository;
    @Autowired
    private GreetingOccurrenceRepository occurrenceRepository;
    @Autowired
    private GreetingTemplateDefaultRepository defaultRepository;
    @Autowired
    private GreetingTemplateOverrideRepository overrideRepository;
    @Autowired
    private GreetingDeliveryRepository deliveryRepository;

    @Test
    void resolvesOnlyActiveNonDeletedEmployeesInTheOccurrenceOrganisation() {
        Organisation organisation = saveOrganisation("Resolve tenant");
        Organisation otherOrganisation = saveOrganisation("Other tenant");
        Employee valid = saveEmployee(organisation, "R-1", " First.Last@Example.COM ", Employee.EmployeeStatus.ACTIVE,
                false);
        saveEmployee(organisation, "R-2", "inactive@example.com", Employee.EmployeeStatus.INACTIVE, false);
        Employee deleted = saveEmployee(organisation, "R-3", "deleted@example.com", Employee.EmployeeStatus.ACTIVE,
                true);
        Employee missing = saveEmployee(organisation, "R-4", null, Employee.EmployeeStatus.ACTIVE, false);
        Employee invalid = saveEmployee(organisation, "R-5", "not-an-email", Employee.EmployeeStatus.ACTIVE, false);
        Employee otherOrgEmployee = saveEmployee(otherOrganisation, "R-6", "other@example.com",
                Employee.EmployeeStatus.ACTIVE, false);
        GreetingOccurrence occurrence = saveOccurrence(organisation, saveOccasion(organisation, "FOUNDERS_DAY", null));

        GreetingRecipientResolution resolution = recipientResolver.resolve(occurrence.getId());

        assertEquals(3, resolution.eligibleCount());
        assertEquals(1, resolution.validCount());
        assertEquals(1, resolution.missingEmailCount());
        assertEquals(1, resolution.invalidEmailCount());
        assertEquals(valid.getId(), resolution.recipients().get(0).employeeId());
        assertEquals("R-1 Employee", resolution.recipients().get(0).employeeName());
        assertEquals("First.Last@example.com", resolution.recipients().get(0).email());

        Map<Long, GreetingRecipientResolution.SkipReason> skipped = resolution.skipped().stream()
                .collect(Collectors.toMap(GreetingRecipientResolution.SkippedRecipient::employeeId,
                        GreetingRecipientResolution.SkippedRecipient::reason));
        assertEquals(GreetingRecipientResolution.SkipReason.MISSING_EMAIL, skipped.get(missing.getId()));
        assertEquals(GreetingRecipientResolution.SkipReason.INVALID_EMAIL, skipped.get(invalid.getId()));
        assertTrue(skipped.keySet().stream().noneMatch(id -> id.equals(deleted.getId())
                || id.equals(otherOrgEmployee.getId())));
    }

    @Test
    void resolvesAnEmployeeWithoutALinkedUserAccount() {
        Organisation organisation = saveOrganisation("No login tenant");
        Employee employee = saveEmployee(organisation, "N-1", "no.login@example.com", Employee.EmployeeStatus.ACTIVE,
                false);
        GreetingOccurrence occurrence = saveOccurrence(organisation, saveOccasion(organisation, "FIRST_DAY", null));

        assertTrue(userRepository.findByEmployeeId(employee.getId()).isEmpty());
        GreetingRecipientResolution resolution = recipientResolver.resolve(occurrence.getId());

        assertEquals(1, resolution.validCount());
        assertEquals(employee.getId(), resolution.recipients().get(0).employeeId());
    }

    @Test
    void resolvesTheNewestActiveDefaultAndTheCustomOverride() {
        Organisation organisation = saveOrganisation("Template tenant");
        GreetingOccasionCatalog catalog = catalogRepository.saveAndFlush(GreetingOccasionCatalog.builder()
                .occasionKey("DIWALI")
                .occasionName("Diwali")
                .defaultRecurrenceType(GreetingRecurrenceType.VARIABLE_ANNUAL_DATE)
                .active(true)
                .build());
        GreetingOccasion occasion = saveOccasion(organisation, "DIWALI", catalog);
        saveDefault(catalog, "DIWALI", 1, "Old default");
        GreetingTemplateDefault latest = saveDefault(catalog, "DIWALI", 2, "Latest default");

        GreetingTemplateService.GreetingTemplateView defaultView = templateService
                .getSelectionView(organisation.getId(), occasion.getId());

        assertEquals("DEFAULT", defaultView.mode());
        assertEquals(latest.getId(), defaultView.defaultTemplateId());
        assertEquals("Latest default", defaultView.subject());

        overrideRepository.saveAndFlush(GreetingTemplateOverride.builder()
                .organisation(organisation)
                .occasion(occasion)
                .templateMode(GreetingTemplateMode.CUSTOM)
                .customSubject("Custom {{occasionName}} for {{employeeName}}")
                .customHtmlBody("<p>Hello {{employeeName}} from {{organisationName}} in {{currentYear}}</p>")
                .build());

        GreetingTemplateService.GreetingTemplateView customView = templateService
                .getSelectionView(organisation.getId(), occasion.getId());

        assertEquals("CUSTOM", customView.mode());
        assertEquals("Custom {{occasionName}} for {{employeeName}}", customView.subject());
    }

    @Test
    void rendersPerEmployeeContentAndCreatesPendingAndSkippedDeliveries() {
        Organisation organisation = saveOrganisation("Sellspark");
        Employee aarav = saveEmployee(organisation, "G-1", "aarav@example.com", Employee.EmployeeStatus.ACTIVE, false);
        Employee diya = saveEmployee(organisation, "G-2", "diya@example.com", Employee.EmployeeStatus.ACTIVE, false);
        Employee noEmail = saveEmployee(organisation, "G-3", null, Employee.EmployeeStatus.ACTIVE, false);
        GreetingOccasion occasion = saveOccasion(organisation, "CHRISTMAS", null);
        overrideRepository.saveAndFlush(GreetingTemplateOverride.builder()
                .organisation(organisation)
                .occasion(occasion)
                .templateMode(GreetingTemplateMode.CUSTOM)
                .customSubject("Merry {{occasionName}}, {{employeeName}}!")
                .customHtmlBody(
                        "<p>Hello {{employeeName}} ({{employeeCode}}; {{employeeEmail}}) from {{organisationName}} in {{currentYear}}.</p>")
                .build());
        GreetingOccurrence occurrence = saveOccurrence(organisation, occasion);

        GreetingDeliveryPreparation preparation = deliveryService.prepareDeliveries(occurrence.getId());

        assertEquals(2, preparation.createdCount());
        assertEquals(0, preparation.existingCount());
        assertEquals(1, preparation.skippedCreatedCount());
        assertEquals(0, preparation.skippedExistingCount());
        assertEquals(2, preparation.renderedGreetings().size());
        Map<Long, GreetingDeliveryPreparation.RenderedGreeting> rendered = preparation.renderedGreetings().stream()
                .collect(Collectors.toMap(GreetingDeliveryPreparation.RenderedGreeting::employeeId,
                        renderedGreeting -> renderedGreeting));
        assertEquals(java.util.Set.of(aarav.getId(), diya.getId()), rendered.keySet());
        assertTrue(rendered.get(aarav.getId()).subject().contains("G-1"));
        assertTrue(rendered.get(aarav.getId()).htmlBody().contains("Sellspark"));
        assertTrue(rendered.get(aarav.getId()).htmlBody().contains("aarav@example.com"));
        assertTrue(rendered.get(diya.getId()).htmlBody().contains("diya@example.com"));
        assertFalse(rendered.get(aarav.getId()).htmlBody().contains("diya@example.com"));
        assertTrue(rendered.get(aarav.getId()).htmlBody()
                .contains(String.valueOf(Year.now(ZoneOffset.UTC).getValue())));
        assertTrue(rendered.get(diya.getId()).subject().contains("G-2"));

        List<GreetingDelivery> deliveries = deliveriesFor(organisation, occurrence);
        assertEquals(3, deliveries.size());
        List<GreetingDelivery> pending = deliveries.stream()
                .filter(delivery -> delivery.getStatus() == GreetingDeliveryStatus.PENDING).toList();
        assertEquals(2, pending.size());
        assertTrue(pending.stream().allMatch(delivery -> delivery.getAttemptCount() == 0));
        assertTrue(pending.stream().allMatch(delivery -> delivery.getSentAt() == null));
        assertTrue(pending.stream().allMatch(
                delivery -> delivery.getOrganisation().getId().equals(organisation.getId())));
        GreetingDelivery skipped = deliveries.stream()
                .filter(delivery -> delivery.getStatus() == GreetingDeliveryStatus.SKIPPED).findFirst().orElseThrow();
        assertEquals(noEmail.getId(), skipped.getEmployee().getId());
        assertEquals("MISSING_EMAIL", skipped.getFailureCode());
        assertNull(skipped.getSentAt());
    }

    @Test
    void employeeOccurrenceFansOutToPersonalAndTeamWithTheSubjectName() {
        Organisation organisation = saveOrganisation("Employee occasion tenant");
        Employee subject = saveEmployee(organisation, "B-1", "subject@example.com",
                Employee.EmployeeStatus.ACTIVE, false);
        subject.setFirstName("Maya");
        subject.setLastName("Rao");
        employeeRepository.saveAndFlush(subject);
        saveEmployee(organisation, "B-2", "colleague@example.com", Employee.EmployeeStatus.ACTIVE, false);
        GreetingOccasion occasion = saveOccasion(organisation, "EMPLOYEE_BIRTHDAY", null);
        overrideRepository.saveAndFlush(GreetingTemplateOverride.builder()
                .organisation(organisation)
                .occasion(occasion)
                .audience(GreetingTemplateAudience.PERSONAL)
                .templateMode(GreetingTemplateMode.CUSTOM)
                .customSubject("Happy birthday {{subjectEmployeeName}}")
                .customHtmlBody("<p>Hello {{employeeName}}</p>")
                .build());
        overrideRepository.saveAndFlush(GreetingTemplateOverride.builder()
                .organisation(organisation)
                .occasion(occasion)
                .audience(GreetingTemplateAudience.TEAM)
                .templateMode(GreetingTemplateMode.CUSTOM)
                .customSubject("Celebrate {{subjectEmployeeName}}")
                .customHtmlBody("<p>It is {{subjectEmployeeName}}'s day, {{employeeName}}</p>")
                .build());
        GreetingOccurrence occurrence = saveOccurrence(organisation, occasion);
        occurrence.setSubjectEmployeeId(subject.getId());
        occurrenceRepository.saveAndFlush(occurrence);

        deliveryProperties.setEnabled(true);
        deliveryProperties.getScheduler().setEnabled(true);
        when(smtpSender.send(any(), anyString(), anyString(), anyString(), anyString(), anyList()))
                .thenReturn(new SmtpSendResult(DeliveryOutcome.SENT, null));

        deliveryWorker.scheduledProcess();

        List<GreetingDelivery> deliveries = deliveriesFor(organisation, occurrence);
        assertEquals(2, deliveries.size());
        Map<Long, GreetingDelivery> byEmployee = deliveries.stream()
                .collect(Collectors.toMap(delivery -> delivery.getEmployee().getId(), delivery -> delivery));
        assertEquals(GreetingTemplateAudience.PERSONAL, byEmployee.get(subject.getId()).getAudience());
        assertTrue(deliveries.stream().allMatch(delivery -> delivery.getStatus() == GreetingDeliveryStatus.SENT));
        assertTrue(deliveries.stream().anyMatch(delivery -> delivery.getAudience() == GreetingTemplateAudience.TEAM));
        verify(smtpSender, times(2)).send(eq(organisation.getId()), anyString(), anyString(),
                org.mockito.ArgumentMatchers.contains("Maya Rao"), anyString(), anyList());
    }

    @Test
    void preparingTwiceDoesNotDuplicateDeliveries() {
        Organisation organisation = saveOrganisation("Idempotent tenant");
        saveEmployee(organisation, "I-1", "idempotent@example.com", Employee.EmployeeStatus.ACTIVE, false);
        GreetingOccasion occasion = saveOccasion(organisation, "IDEMPOTENT_DAY", null);
        saveDefault(null, "IDEMPOTENT_DAY", 1, "Hello {{employeeName}}");
        GreetingOccurrence occurrence = saveOccurrence(organisation, occasion);

        GreetingDeliveryPreparation first = deliveryService.prepareDeliveries(occurrence.getId());
        GreetingDeliveryPreparation second = deliveryService.prepareDeliveries(occurrence.getId());

        assertEquals(1, first.createdCount());
        assertEquals(0, first.existingCount());
        assertEquals(0, second.createdCount());
        assertEquals(1, second.existingCount());
        assertEquals(1, deliveriesFor(organisation, occurrence).size());
    }

    @Test
    void scheduledWorkerPreparesDueOccurrencesAndSendsOnlyEligibleDeliveriesOnce() {
        Organisation organisation = saveOrganisation("Scheduled tenant");
        Employee recipient = saveEmployee(organisation, "S-1", "scheduled@example.com",
                Employee.EmployeeStatus.ACTIVE, false);
        saveEmployee(organisation, "S-2", "scheduled.inactive@example.com",
                Employee.EmployeeStatus.INACTIVE, false);

        GreetingOccasion dueOccasion = saveOccasion(organisation, "SCHEDULED_DAY", null);
        overrideRepository.saveAndFlush(GreetingTemplateOverride.builder()
                .organisation(organisation)
                .occasion(dueOccasion)
                .templateMode(GreetingTemplateMode.CUSTOM)
                .customSubject("{{occasionName}} wishes for {{employeeName}}")
                .customHtmlBody("<p>Hello {{employeeName}} ({{employeeEmail}}) from {{organisationName}}</p>")
                .build());
        GreetingOccurrence dueOccurrence = saveOccurrence(organisation, dueOccasion);

        GreetingOccasion futureOccasion = saveOccasion(organisation, "FUTURE_DAY", null);
        saveDefault(null, "FUTURE_DAY", 1, "Future {{employeeName}}");
        GreetingOccurrence futureOccurrence = saveOccurrence(organisation, futureOccasion,
                LocalDateTime.now(ZoneOffset.UTC).plusHours(1));
        deliveryService.prepareDeliveries(futureOccurrence.getId());

        GreetingOccasion disabledOccasion = saveOccasion(organisation, "DISABLED_DAY", null);
        disabledOccasion.setEnabled(false);
        occasionRepository.saveAndFlush(disabledOccasion);
        saveDefault(null, "DISABLED_DAY", 1, "Disabled {{employeeName}}");
        GreetingOccurrence disabledOccurrence = saveOccurrence(organisation, disabledOccasion);
        deliveryService.prepareDeliveries(disabledOccurrence.getId());

        deliveryProperties.setEnabled(true);
        deliveryProperties.getScheduler().setEnabled(true);
        when(smtpSender.send(eq(organisation.getId()), eq("scheduled@example.com"), eq("S-1 Employee"),
                anyString(), anyString(), anyList()))
                .thenReturn(new SmtpSendResult(DeliveryOutcome.SENT, null));

        deliveryWorker.scheduledProcess();
        deliveryWorker.scheduledProcess();

        List<GreetingDelivery> dueDeliveries = deliveriesFor(organisation, dueOccurrence);
        assertEquals(1, dueDeliveries.size());
        assertEquals(GreetingDeliveryStatus.SENT, dueDeliveries.get(0).getStatus());
        assertNotNull(dueDeliveries.get(0).getSentAt());
        assertEquals(1, deliveriesFor(organisation, futureOccurrence).size());
        assertEquals(GreetingDeliveryStatus.PENDING,
                deliveriesFor(organisation, futureOccurrence).get(0).getStatus());
        assertEquals(1, deliveriesFor(organisation, disabledOccurrence).size());
        assertEquals(GreetingDeliveryStatus.PENDING,
                deliveriesFor(organisation, disabledOccurrence).get(0).getStatus());

        org.mockito.ArgumentCaptor<String> subject = org.mockito.ArgumentCaptor.forClass(String.class);
        org.mockito.ArgumentCaptor<String> htmlBody = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(smtpSender, times(1)).send(eq(organisation.getId()), eq("scheduled@example.com"),
                eq(recipient.getFirstName() + " Employee"), subject.capture(), htmlBody.capture(), anyList());
        assertEquals("SCHEDULED_DAY wishes for " + recipient.getFirstName() + " Employee", subject.getValue());
        assertTrue(htmlBody.getValue().contains("Scheduled tenant"));
        assertTrue(htmlBody.getValue().contains(recipient.getFirstName()));
        assertTrue(htmlBody.getValue().contains("scheduled@example.com"));
    }

    @Test
    void concurrentPreparationCannotCreateDuplicateDeliveries() throws Exception {
        Organisation organisation = saveOrganisation("Concurrent tenant");
        saveEmployee(organisation, "C-1", "concurrent.one@example.com", Employee.EmployeeStatus.ACTIVE, false);
        saveEmployee(organisation, "C-2", "concurrent.two@example.com", Employee.EmployeeStatus.ACTIVE, false);
        saveEmployee(organisation, "C-3", "concurrent.three@example.com", Employee.EmployeeStatus.ACTIVE, false);
        GreetingOccasion occasion = saveOccasion(organisation, "CONCURRENT_DAY", null);
        saveDefault(null, "CONCURRENT_DAY", 1, "Hello {{employeeName}}");
        GreetingOccurrence occurrence = saveOccurrence(organisation, occasion);
        CyclicBarrier start = new CyclicBarrier(2);
        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            Future<GreetingDeliveryPreparation> first = executor.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return deliveryService.prepareDeliveries(occurrence.getId());
            });
            Future<GreetingDeliveryPreparation> second = executor.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return deliveryService.prepareDeliveries(occurrence.getId());
            });

            assertNotNull(first.get(30, TimeUnit.SECONDS));
            assertNotNull(second.get(30, TimeUnit.SECONDS));
            assertEquals(3, deliveriesFor(organisation, occurrence).size());
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void claimsAtomicallyAndRejectsIllegalTransitions() {
        Organisation organisation = saveOrganisation("Claim tenant");
        saveEmployee(organisation, "K-1", "claim@example.com", Employee.EmployeeStatus.ACTIVE, false);
        GreetingOccasion occasion = saveOccasion(organisation, "CLAIM_DAY", null);
        saveDefault(null, "CLAIM_DAY", 1, "Hello {{employeeName}}");
        GreetingOccurrence occurrence = saveOccurrence(organisation, occasion);
        deliveryService.prepareDeliveries(occurrence.getId());
        GreetingDelivery delivery = deliveriesFor(organisation, occurrence).get(0);

        GreetingDeliveryClaim firstClaim = deliveryService
                .claim(organisation.getId(), delivery.getId(), Duration.ofMinutes(5)).orElseThrow();
        assertEquals(GreetingDeliveryStatus.PROCESSING, firstClaim.delivery().getStatus());
        assertEquals(1, firstClaim.delivery().getAttemptCount());
        assertTrue(deliveryService.claim(organisation.getId(), delivery.getId(), Duration.ofMinutes(5)).isEmpty());

        assertTrue(deliveryService.complete(organisation.getId(), delivery.getId(), firstClaim.claimToken(),
                DeliveryOutcome.DEFINITELY_NOT_SENT, "SMTP_CONNECT_REFUSED"));

        GreetingDelivery failed = deliveryRepository.findById(delivery.getId()).orElseThrow();
        assertEquals(GreetingDeliveryStatus.FAILED, failed.getStatus());
        assertEquals("SMTP_CONNECT_REFUSED", failed.getFailureCode());
        assertNull(failed.getClaimToken());

        GreetingDeliveryClaim secondClaim = deliveryService
                .claim(organisation.getId(), delivery.getId(), Duration.ofMinutes(5)).orElseThrow();
        assertEquals(2, secondClaim.delivery().getAttemptCount());

        assertTrue(deliveryService.complete(organisation.getId(), delivery.getId(), secondClaim.claimToken(),
                DeliveryOutcome.SENT, null));
        GreetingDelivery sent = deliveryRepository.findById(delivery.getId()).orElseThrow();
        assertEquals(GreetingDeliveryStatus.SENT, sent.getStatus());
        assertNotNull(sent.getSentAt());
        assertNull(sent.getFailureCode());

        assertThrows(IllegalStateException.class,
                () -> deliveryService.transition(organisation.getId(), delivery.getId(),
                        GreetingDeliveryStatus.PROCESSING, null));
        assertThrows(IllegalStateException.class,
                () -> deliveryService.transition(organisation.getId(), delivery.getId(),
                        GreetingDeliveryStatus.FAILED, "TOO_LATE"));
    }

    @Test
    void expiredLeaseIsQuarantinedAsUnknownAndCannotBeReclaimed() {
        Organisation organisation = saveOrganisation("Lease tenant");
        saveEmployee(organisation, "L-1", "lease@example.com", Employee.EmployeeStatus.ACTIVE, false);
        GreetingOccasion occasion = saveOccasion(organisation, "LEASE_DAY", null);
        saveDefault(null, "LEASE_DAY", 1, "Hello {{employeeName}}");
        GreetingOccurrence occurrence = saveOccurrence(organisation, occasion);
        deliveryService.prepareDeliveries(occurrence.getId());
        GreetingDelivery delivery = deliveriesFor(organisation, occurrence).get(0);
        GreetingDeliveryClaim claim = deliveryService
                .claim(organisation.getId(), delivery.getId(), Duration.ofMinutes(1)).orElseThrow();

        int recovered = deliveryService.recoverExpiredLeases(LocalDateTime.now().plusMinutes(2));

        assertEquals(1, recovered);
        GreetingDelivery recoveredDelivery = deliveryRepository.findById(delivery.getId()).orElseThrow();
        assertEquals(GreetingDeliveryStatus.UNKNOWN, recoveredDelivery.getStatus());
        assertEquals("LEASE_EXPIRED", recoveredDelivery.getFailureCode());
        assertNull(recoveredDelivery.getClaimToken());
        assertEquals(1, recoveredDelivery.getAttemptCount());
        assertTrue(deliveryService.claim(organisation.getId(), delivery.getId(), Duration.ofMinutes(5)).isEmpty());
        assertFalse(deliveryService.complete(organisation.getId(), delivery.getId(), claim.claimToken(),
                DeliveryOutcome.SENT, null));
    }

    @Test
    void administratorCannotPrepareAnotherOrganisationsOccurrence() {
        Organisation ownOrganisation = saveOrganisation("Administrator tenant");
        Organisation otherOrganisation = saveOrganisation("Other tenant");
        User administrator = saveAdministrator(ownOrganisation, "admin@example.test");
        GreetingOccurrence otherOccurrence = saveOccurrence(otherOrganisation,
                saveOccasion(otherOrganisation, "OTHER_DAY", null));
        UserPrincipal principal = UserPrincipal.builder()
                .id(administrator.getId())
                .organisationId(ownOrganisation.getId())
                .build();

        assertThrows(GreetingNotFoundException.class,
                () -> deliveryService.prepareDeliveriesForAdministrator(principal, otherOccurrence.getId()));
        assertTrue(deliveriesFor(otherOrganisation, otherOccurrence).isEmpty());
    }

    @Test
    void preparationFailsWhenNoTemplateIsAvailable() {
        Organisation organisation = saveOrganisation("No template tenant");
        saveEmployee(organisation, "T-1", "no.template@example.com", Employee.EmployeeStatus.ACTIVE, false);
        GreetingOccurrence occurrence = saveOccurrence(organisation,
                saveOccasion(organisation, "NO_TEMPLATE_DAY", null));

        assertThrows(IllegalStateException.class,
                () -> deliveryService.prepareDeliveries(occurrence.getId()));
        assertTrue(deliveriesFor(organisation, occurrence).isEmpty());
    }

    private Organisation saveOrganisation(String name) {
        return organisationRepository.saveAndFlush(Organisation.builder()
                .name(name)
                .timeZone("UTC")
                .isActive(true)
                .build());
    }

    private Employee saveEmployee(Organisation organisation, String code, String email,
            Employee.EmployeeStatus status, boolean deleted) {
        return employeeRepository.saveAndFlush(Employee.builder()
                .organisation(organisation)
                .employeeCode(code)
                .firstName(code)
                .lastName("Employee")
                .email(email)
                .employmentType(Employee.EmploymentType.FULLTIME)
                .status(status)
                .deleted(deleted)
                .build());
    }

    private User saveAdministrator(Organisation organisation, String email) {
        return userRepository.saveAndFlush(User.builder()
                .organisation(organisation)
                .email(email)
                .passwordHash("test-password-hash")
                .systemRole(User.SystemRole.ORG_ADMIN)
                .isActive(true)
                .build());
    }

    private GreetingOccasion saveOccasion(Organisation organisation, String key, GreetingOccasionCatalog catalog) {
        return occasionRepository.saveAndFlush(GreetingOccasion.builder()
                .organisation(organisation)
                .systemCatalog(catalog)
                .occasionKey(key)
                .occasionName(key)
                .enabled(true)
                .recurrenceType(GreetingRecurrenceType.VARIABLE_ANNUAL_DATE)
                .timezone("UTC")
                .build());
    }

    private GreetingOccurrence saveOccurrence(Organisation organisation, GreetingOccasion occasion) {
        return saveOccurrence(organisation, occasion, LocalDateTime.now(ZoneOffset.UTC).minusMinutes(1));
    }

    private GreetingOccurrence saveOccurrence(
            Organisation organisation, GreetingOccasion occasion, LocalDateTime scheduled) {
        return occurrenceRepository.saveAndFlush(GreetingOccurrence.builder()
                .organisation(organisation)
                .occasion(occasion)
                .occurrenceYear(scheduled.getYear())
                .scheduledLocalDateTime(scheduled)
                .timezone("UTC")
                .scheduledAtUtc(scheduled)
                .build());
    }

    private GreetingTemplateDefault saveDefault(GreetingOccasionCatalog catalog, String key, int version,
            String subject) {
        GreetingOccasionCatalog resolvedCatalog = catalog != null
                ? catalog
                : catalogRepository.saveAndFlush(GreetingOccasionCatalog.builder()
                        .occasionKey(key)
                        .occasionName(key)
                        .defaultRecurrenceType(GreetingRecurrenceType.VARIABLE_ANNUAL_DATE)
                        .active(true)
                        .build());
        return defaultRepository.saveAndFlush(GreetingTemplateDefault.builder()
                .occasionCatalog(resolvedCatalog)
                .occasionKey(key)
                .version(version)
                .subject(subject)
                .htmlBody("<p>Hello {{employeeName}}</p>")
                .active(true)
                .build());
    }

    private List<GreetingDelivery> deliveriesFor(Organisation organisation, GreetingOccurrence occurrence) {
        return deliveryRepository.findAllByOrganisation_IdAndOccurrence_Id(
                organisation.getId(), occurrence.getId());
    }
}
