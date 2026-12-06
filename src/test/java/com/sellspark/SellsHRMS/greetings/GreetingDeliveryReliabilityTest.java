package com.sellspark.SellsHRMS.greetings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.greetings.GreetingDelivery;
import com.sellspark.SellsHRMS.entity.greetings.GreetingDeliveryStatus;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccasion;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccasionCatalog;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccurrence;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccurrenceStatus;
import com.sellspark.SellsHRMS.entity.greetings.GreetingRecurrenceType;
import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateAudience;
import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateDefault;
import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateMode;
import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateOverride;
import com.sellspark.SellsHRMS.exception.greetings.GreetingNotFoundException;
import com.sellspark.SellsHRMS.notification.util.AesEncryptionUtil;
import com.sellspark.SellsHRMS.repository.EmployeeRepository;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingDeliveryRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingOccasionCatalogRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingOccasionRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingOccurrenceRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingTemplateDefaultRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingTemplateOverrideRepository;
import com.sellspark.SellsHRMS.service.greetings.GreetingDeliveryPreparation;
import com.sellspark.SellsHRMS.service.greetings.GreetingDeliveryService;
import com.sellspark.SellsHRMS.service.greetings.GreetingDeliveryService.DeliveryOutcome;
import com.sellspark.SellsHRMS.service.greetings.GreetingDeliveryService.GreetingDeliveryClaim;
import com.sellspark.SellsHRMS.service.greetings.GreetingDeliveryService.GreetingDeliveryClaimData;
import com.sellspark.SellsHRMS.service.greetings.GreetingDeliveryWriter;
import com.sellspark.SellsHRMS.service.greetings.GreetingOrganisationContextService;
import com.sellspark.SellsHRMS.service.greetings.GreetingRecipientResolver;
import com.sellspark.SellsHRMS.service.greetings.GreetingTemplateRenderer;
import com.sellspark.SellsHRMS.service.greetings.GreetingTemplateService;

@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:greetingreliability;MODE=MySQL;NON_KEYWORDS=MONTH,YEAR;DB_CLOSE_DELAY=-1"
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
        GreetingDeliveryService.class
})
class GreetingDeliveryReliabilityTest {

    @Autowired
    private GreetingDeliveryService deliveryService;
    @Autowired
    private GreetingDeliveryRepository deliveryRepository;
    @Autowired
    private OrganisationRepository organisationRepository;
    @Autowired
    private EmployeeRepository employeeRepository;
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
    private PlatformTransactionManager transactionManager;

    @Test
    void preparationCommitsDeliveriesWhenTheOuterTransactionRollsBack() {
        Organisation organisation = saveOrganisation("Outer transaction tenant");
        saveEmployee(organisation, "TX-1", "outer.tx@example.com", null, false);
        GreetingOccasion occasion = saveOccasion(organisation, "OUTER_TX_DAY", null);
        saveDefault("OUTER_TX_DAY", 1, "Hello {{employeeName}}");
        GreetingOccurrence occurrence = saveOccurrence(organisation, occasion);
        TransactionTemplate transactions = new TransactionTemplate(transactionManager);

        GreetingDeliveryPreparation preparation = transactions.execute(status -> {
            GreetingDeliveryPreparation result = deliveryService.prepareDeliveries(occurrence.getId());
            status.setRollbackOnly();
            return result;
        });

        assertNotNull(preparation);
        assertEquals(1, preparation.createdCount());
        List<GreetingDelivery> deliveries = deliveriesFor(organisation, occurrence);
        assertEquals(1, deliveries.size());
        assertEquals(GreetingDeliveryStatus.PENDING, deliveries.get(0).getStatus());
    }

    @Test
    void existingDeliveryForOneRecipientDoesNotAbortTheRestOfTheBatch() {
        Organisation organisation = saveOrganisation("Partial batch tenant");
        saveEmployee(organisation, "PB-1", "batch.one@example.com", null, false);
        Employee existing = saveEmployee(organisation, "PB-2", "batch.two@example.com", null, false);
        saveEmployee(organisation, "PB-3", "batch.three@example.com", null, false);
        GreetingOccasion occasion = saveOccasion(organisation, "PARTIAL_DAY", null);
        saveDefault("PARTIAL_DAY", 1, "Hello {{employeeName}}");
        GreetingOccurrence occurrence = saveOccurrence(organisation, occasion);
        deliveryRepository.saveAndFlush(GreetingDelivery.builder()
                .organisation(organisation)
                .occurrence(occurrence)
                .employee(existing)
                .audience(GreetingTemplateAudience.ORGANISATION)
                .build());

        GreetingDeliveryPreparation preparation = deliveryService.prepareDeliveries(occurrence.getId());

        assertEquals(2, preparation.createdCount());
        assertEquals(1, preparation.existingCount());
        assertEquals(3, deliveriesFor(organisation, occurrence).size());
    }

    @Test
    void completionRequiresTheCurrentClaimToken() {
        Organisation organisation = saveOrganisation("Ownership tenant");
        saveEmployee(organisation, "OW-1", "ownership@example.com", null, false);
        GreetingOccasion occasion = saveOccasion(organisation, "OWNERSHIP_DAY", null);
        saveDefault("OWNERSHIP_DAY", 1, "Hello {{employeeName}}");
        GreetingOccurrence occurrence = saveOccurrence(organisation, occasion);
        deliveryService.prepareDeliveries(occurrence.getId());
        GreetingDelivery delivery = deliveriesFor(organisation, occurrence).get(0);
        GreetingDeliveryClaim claim = deliveryService
                .claim(organisation.getId(), delivery.getId(), Duration.ofMinutes(5)).orElseThrow();

        assertFalse(deliveryService.complete(organisation.getId(), delivery.getId(), "not-the-token",
                DeliveryOutcome.SENT, null));
        assertEquals(GreetingDeliveryStatus.PROCESSING,
                deliveryRepository.findById(delivery.getId()).orElseThrow().getStatus());

        assertTrue(deliveryService.complete(organisation.getId(), delivery.getId(), claim.claimToken(),
                DeliveryOutcome.SENT, null));
        GreetingDelivery sent = deliveryRepository.findById(delivery.getId()).orElseThrow();
        assertEquals(GreetingDeliveryStatus.SENT, sent.getStatus());
        assertNotNull(sent.getSentAt());
        assertNull(sent.getClaimToken());
    }

    @Test
    void ambiguousOutcomeBecomesUnknownAndIsNeverAutomaticallyClaimable() {
        Organisation organisation = saveOrganisation("Ambiguous tenant");
        saveEmployee(organisation, "AM-1", "ambiguous@example.com", null, false);
        GreetingOccasion occasion = saveOccasion(organisation, "AMBIGUOUS_DAY", null);
        saveDefault("AMBIGUOUS_DAY", 1, "Hello {{employeeName}}");
        GreetingOccurrence occurrence = saveOccurrence(organisation, occasion);
        deliveryService.prepareDeliveries(occurrence.getId());
        GreetingDelivery delivery = deliveriesFor(organisation, occurrence).get(0);
        GreetingDeliveryClaim claim = deliveryService
                .claim(organisation.getId(), delivery.getId(), Duration.ofMinutes(5)).orElseThrow();

        assertTrue(deliveryService.complete(organisation.getId(), delivery.getId(), claim.claimToken(),
                DeliveryOutcome.AMBIGUOUS, "SMTP_TIMEOUT"));
        GreetingDelivery unknown = deliveryRepository.findById(delivery.getId()).orElseThrow();
        assertEquals(GreetingDeliveryStatus.UNKNOWN, unknown.getStatus());
        assertEquals("SMTP_TIMEOUT", unknown.getFailureCode());
        assertNull(unknown.getSentAt());
        assertTrue(deliveryService.claim(organisation.getId(), delivery.getId(), Duration.ofMinutes(5)).isEmpty());
        assertThrows(IllegalStateException.class, () -> deliveryService.transition(organisation.getId(),
                delivery.getId(), GreetingDeliveryStatus.PROCESSING, null));
    }

    @Test
    void definitelyNotSentFailureIsRetryableByClaim() {
        Organisation organisation = saveOrganisation("Not sent tenant");
        saveEmployee(organisation, "NS-1", "not.sent@example.com", null, false);
        GreetingOccasion occasion = saveOccasion(organisation, "NOT_SENT_DAY", null);
        saveDefault("NOT_SENT_DAY", 1, "Hello {{employeeName}}");
        GreetingOccurrence occurrence = saveOccurrence(organisation, occasion);
        deliveryService.prepareDeliveries(occurrence.getId());
        GreetingDelivery delivery = deliveriesFor(organisation, occurrence).get(0);
        GreetingDeliveryClaim claim = deliveryService
                .claim(organisation.getId(), delivery.getId(), Duration.ofMinutes(5)).orElseThrow();

        assertTrue(deliveryService.complete(organisation.getId(), delivery.getId(), claim.claimToken(),
                DeliveryOutcome.DEFINITELY_NOT_SENT, "SMTP_AUTH_FAILED"));

        GreetingDelivery failed = deliveryRepository.findById(delivery.getId()).orElseThrow();
        assertEquals(GreetingDeliveryStatus.FAILED, failed.getStatus());
        GreetingDeliveryClaim retryClaim = deliveryService
                .claim(organisation.getId(), delivery.getId(), Duration.ofMinutes(5)).orElseThrow();
        assertEquals(2, retryClaim.delivery().getAttemptCount());
    }

    @Test
    void defaultTemplateIdentityIsSnapshottedAndNotUpgradedByLaterVersions() {
        Organisation organisation = saveOrganisation("Default snapshot tenant");
        saveEmployee(organisation, "DS-1", "default.snapshot@example.com", null, false);
        GreetingOccasionCatalog catalog = saveCatalog("DEFAULT_SNAPSHOT");
        GreetingOccasion occasion = saveOccasion(organisation, "DEFAULT_SNAPSHOT", catalog);
        saveDefault(catalog, "DEFAULT_SNAPSHOT", 1, "Old default");
        GreetingTemplateDefault selected = saveDefault(catalog, "DEFAULT_SNAPSHOT", 2, "Selected default");
        GreetingOccurrence occurrence = saveOccurrence(organisation, occasion);

        deliveryService.prepareDeliveries(occurrence.getId());
        GreetingDelivery delivery = deliveriesFor(organisation, occurrence).get(0);
        assertEquals(GreetingTemplateMode.DEFAULT, delivery.getTemplateMode());
        assertEquals(selected.getId(), delivery.getTemplateDefaultId());
        assertEquals(2, delivery.getTemplateDefaultVersion().intValue());
        assertNull(delivery.getCustomSubjectSnapshot());

        saveDefault(catalog, "DEFAULT_SNAPSHOT", 3, "Newer default");
        GreetingDeliveryPreparation second = deliveryService.prepareDeliveries(occurrence.getId());

        assertEquals(0, second.createdCount());
        GreetingDelivery reloaded = deliveryRepository.findById(delivery.getId()).orElseThrow();
        assertEquals(selected.getId(), reloaded.getTemplateDefaultId());
        assertEquals(2, reloaded.getTemplateDefaultVersion().intValue());
    }

    @Test
    void customTemplateSnapshotSurvivesLaterEdits() {
        Organisation organisation = saveOrganisation("Custom snapshot tenant");
        saveEmployee(organisation, "CS-1", "custom.snapshot@example.com", null, false);
        GreetingOccasion occasion = saveOccasion(organisation, "CUSTOM_SNAPSHOT", null);
        GreetingTemplateOverride override = overrideRepository.saveAndFlush(GreetingTemplateOverride.builder()
                .organisation(organisation)
                .occasion(occasion)
                .templateMode(GreetingTemplateMode.CUSTOM)
                .customSubject("First {{employeeName}}")
                .customHtmlBody("<p>First {{organisationName}}</p>")
                .build());
        GreetingOccurrence occurrence = saveOccurrence(organisation, occasion);
        deliveryService.prepareDeliveries(occurrence.getId());
        GreetingDelivery delivery = deliveriesFor(organisation, occurrence).get(0);
        assertEquals(GreetingTemplateMode.CUSTOM, delivery.getTemplateMode());
        assertEquals("First {{employeeName}}", delivery.getCustomSubjectSnapshot());
        assertEquals("<p>First {{organisationName}}</p>", delivery.getCustomHtmlSnapshot());
        assertNull(delivery.getTemplateDefaultId());

        override.setCustomSubject("Second {{employeeName}}");
        override.setCustomHtmlBody("<p>Second {{organisationName}}</p>");
        overrideRepository.saveAndFlush(override);
        deliveryService.prepareDeliveries(occurrence.getId());

        GreetingDelivery reloaded = deliveryRepository.findById(delivery.getId()).orElseThrow();
        assertEquals("First {{employeeName}}", reloaded.getCustomSubjectSnapshot());
        assertEquals("<p>First {{organisationName}}</p>", reloaded.getCustomHtmlSnapshot());
    }

    @Test
    void skippedRecipientsAreRecordedOnceWithTheirReasons() {
        Organisation organisation = saveOrganisation("Skipped tenant");
        saveEmployee(organisation, "SK-1", "valid@example.com", null, false);
        Employee missing = saveEmployee(organisation, "SK-2", null, null, false);
        Employee invalid = saveEmployee(organisation, "SK-3", "not-an-email", null, false);
        GreetingOccasion occasion = saveOccasion(organisation, "SKIPPED_DAY", null);
        saveDefault("SKIPPED_DAY", 1, "Hello {{employeeName}}");
        GreetingOccurrence occurrence = saveOccurrence(organisation, occasion);

        GreetingDeliveryPreparation first = deliveryService.prepareDeliveries(occurrence.getId());
        GreetingDeliveryPreparation second = deliveryService.prepareDeliveries(occurrence.getId());

        assertEquals(1, first.createdCount());
        assertEquals(2, first.skippedCreatedCount());
        assertEquals(0, second.createdCount());
        assertEquals(0, second.skippedCreatedCount());
        assertEquals(2, second.skippedExistingCount());
        List<GreetingDelivery> deliveries = deliveriesFor(organisation, occurrence);
        assertEquals(3, deliveries.size());
        Map<Long, GreetingDelivery> skipped = deliveries.stream()
                .filter(delivery -> delivery.getStatus() == GreetingDeliveryStatus.SKIPPED)
                .collect(Collectors.toMap(delivery -> delivery.getEmployee().getId(), delivery -> delivery));
        assertEquals(2, skipped.size());
        assertEquals("MISSING_EMAIL", skipped.get(missing.getId()).getFailureCode());
        assertEquals("INVALID_EMAIL", skipped.get(invalid.getId()).getFailureCode());
        assertTrue(skipped.values().stream().allMatch(delivery -> delivery.getSentAt() == null));
    }

    @Test
    void cancelledOccurrenceCannotBePrepared() {
        Organisation organisation = saveOrganisation("Cancelled tenant");
        saveEmployee(organisation, "CX-1", "cancelled@example.com", null, false);
        GreetingOccasion occasion = saveOccasion(organisation, "CANCELLED_DAY", null);
        saveDefault("CANCELLED_DAY", 1, "Hello {{employeeName}}");
        GreetingOccurrence occurrence = saveOccurrence(organisation, occasion);
        occurrence.setStatus(GreetingOccurrenceStatus.CANCELLED);
        occurrenceRepository.saveAndFlush(occurrence);

        assertThrows(IllegalStateException.class,
                () -> deliveryService.prepareDeliveries(occurrence.getId()));
        assertTrue(deliveriesFor(organisation, occurrence).isEmpty());
    }

    @Test
    void completedOccurrenceCannotBePrepared() {
        Organisation organisation = saveOrganisation("Completed tenant");
        saveEmployee(organisation, "CP-1", "completed@example.com", null, false);
        GreetingOccasion occasion = saveOccasion(organisation, "COMPLETED_DAY", null);
        saveDefault("COMPLETED_DAY", 1, "Hello {{employeeName}}");
        GreetingOccurrence occurrence = saveOccurrence(organisation, occasion);
        occurrence.setStatus(GreetingOccurrenceStatus.COMPLETED);
        occurrenceRepository.saveAndFlush(occurrence);

        assertThrows(IllegalStateException.class,
                () -> deliveryService.prepareDeliveries(occurrence.getId()));
        assertTrue(deliveriesFor(organisation, occurrence).isEmpty());
    }

    @Test
    void claimIsRejectedAfterCancellationButAnEarlierClaimKeepsOwnership() {
        Organisation organisation = saveOrganisation("Cancellation race tenant");
        saveEmployee(organisation, "CR-1", "race.one@example.com", null, false);
        saveEmployee(organisation, "CR-2", "race.two@example.com", null, false);
        GreetingOccasion occasion = saveOccasion(organisation, "RACE_DAY", null);
        saveDefault("RACE_DAY", 1, "Hello {{employeeName}}");
        GreetingOccurrence occurrence = saveOccurrence(organisation, occasion);
        deliveryService.prepareDeliveries(occurrence.getId());
        List<GreetingDelivery> deliveries = deliveriesFor(organisation, occurrence);
        GreetingDelivery claimedBeforeCancel = deliveries.get(0);
        GreetingDelivery unclaimed = deliveries.get(1);
        GreetingDeliveryClaim claim = deliveryService
                .claim(organisation.getId(), claimedBeforeCancel.getId(), Duration.ofMinutes(5)).orElseThrow();

        occurrence.setStatus(GreetingOccurrenceStatus.CANCELLED);
        occurrenceRepository.saveAndFlush(occurrence);

        assertTrue(deliveryService.claim(organisation.getId(), unclaimed.getId(), Duration.ofMinutes(5)).isEmpty());
        assertEquals(GreetingDeliveryStatus.PENDING,
                deliveryRepository.findById(unclaimed.getId()).orElseThrow().getStatus());
        assertTrue(deliveryService.complete(organisation.getId(), claimedBeforeCancel.getId(), claim.claimToken(),
                DeliveryOutcome.SENT, null));
    }

    @Test
    void processingOccurrenceStillAllowsPreparationAndClaim() {
        Organisation organisation = saveOrganisation("Processing tenant");
        saveEmployee(organisation, "PR-1", "processing@example.com", null, false);
        GreetingOccasion occasion = saveOccasion(organisation, "PROCESSING_DAY", null);
        saveDefault("PROCESSING_DAY", 1, "Hello {{employeeName}}");
        GreetingOccurrence occurrence = saveOccurrence(organisation, occasion);
        occurrence.setStatus(GreetingOccurrenceStatus.PROCESSING);
        occurrenceRepository.saveAndFlush(occurrence);

        assertEquals(1, deliveryService.prepareDeliveries(occurrence.getId()).createdCount());
        GreetingDelivery delivery = deliveriesFor(organisation, occurrence).get(0);
        assertTrue(deliveryService.claim(organisation.getId(), delivery.getId(), Duration.ofMinutes(5)).isPresent());
    }

    @Test
    void anotherTenantCannotClaimCompleteOrTransitionTheDelivery() {
        Organisation owner = saveOrganisation("Delivery owner tenant");
        Organisation other = saveOrganisation("Other tenant");
        saveEmployee(owner, "TN-1", "tenant.owner@example.com", null, false);
        GreetingOccasion occasion = saveOccasion(owner, "TENANT_DAY", null);
        saveDefault("TENANT_DAY", 1, "Hello {{employeeName}}");
        GreetingOccurrence occurrence = saveOccurrence(owner, occasion);
        deliveryService.prepareDeliveries(occurrence.getId());
        GreetingDelivery delivery = deliveriesFor(owner, occurrence).get(0);
        GreetingDeliveryClaim claim = deliveryService
                .claim(owner.getId(), delivery.getId(), Duration.ofMinutes(5)).orElseThrow();

        assertFalse(deliveryService.complete(other.getId(), delivery.getId(), claim.claimToken(),
                DeliveryOutcome.SENT, null));
        assertThrows(GreetingNotFoundException.class,
                () -> deliveryService.transition(other.getId(), delivery.getId(),
                        GreetingDeliveryStatus.SKIPPED, "MANUAL_SKIP"));
        assertTrue(deliveryService.claim(other.getId(), delivery.getId(), Duration.ofMinutes(5)).isEmpty());
        assertEquals(GreetingDeliveryStatus.PROCESSING,
                deliveryRepository.findById(delivery.getId()).orElseThrow().getStatus());
        assertTrue(deliveryService.complete(owner.getId(), delivery.getId(), claim.claimToken(),
                DeliveryOutcome.SENT, null));
    }

    @Test
    void transitionCannotStartProcessingWithoutAClaim() {
        Organisation organisation = saveOrganisation("Transition tenant");
        saveEmployee(organisation, "TR-1", "transition@example.com", null, false);
        GreetingOccasion occasion = saveOccasion(organisation, "TRANSITION_DAY", null);
        saveDefault("TRANSITION_DAY", 1, "Hello {{employeeName}}");
        GreetingOccurrence occurrence = saveOccurrence(organisation, occasion);
        deliveryService.prepareDeliveries(occurrence.getId());
        GreetingDelivery delivery = deliveriesFor(organisation, occurrence).get(0);

        assertThrows(IllegalStateException.class, () -> deliveryService.transition(organisation.getId(),
                delivery.getId(), GreetingDeliveryStatus.PROCESSING, null));
        assertEquals(GreetingDeliveryStatus.PENDING,
                deliveryRepository.findById(delivery.getId()).orElseThrow().getStatus());
    }

    @Test
    void workerClaimIsTenantScopedAndDoesNotReclaimTerminalFailures() {
        Organisation organisation = saveOrganisation("Worker claim tenant");
        Organisation other = saveOrganisation("Worker other tenant");
        saveEmployee(organisation, "WC-1", "worker.claim@example.com", null, false);
        GreetingOccasion occasion = saveOccasion(organisation, "WORKER_CLAIM_DAY", null);
        saveDefault("WORKER_CLAIM_DAY", 1, "Hello {{employeeName}}");
        GreetingOccurrence occurrence = saveOccurrence(organisation, occasion);
        deliveryService.prepareDeliveries(occurrence.getId());
        GreetingDelivery delivery = deliveriesFor(organisation, occurrence).get(0);

        assertNull(deliveryService.claimForProcessing(other.getId(), delivery.getId(), Duration.ofMinutes(5)));
        GreetingDeliveryClaimData claim = deliveryService.claimForProcessing(
                organisation.getId(), delivery.getId(), Duration.ofMinutes(5));
        assertNotNull(claim);
        assertEquals(1, claim.attemptCount());
        assertEquals("WORKER_CLAIM_DAY", claim.occasionKey());
        assertEquals("Worker claim tenant", claim.organisationName());

        assertTrue(deliveryService.complete(organisation.getId(), delivery.getId(), claim.claimToken(),
                DeliveryOutcome.DEFINITELY_NOT_SENT, "SMTP_AUTH_FAILED"));
        assertEquals(GreetingDeliveryStatus.FAILED,
                deliveryRepository.findById(delivery.getId()).orElseThrow().getStatus());

        assertNull(deliveryService.claimForProcessing(organisation.getId(), delivery.getId(),
                Duration.ofMinutes(5)));
        assertNull(deliveryService.claimForProcessing(other.getId(), delivery.getId(),
                Duration.ofMinutes(5)));
    }

    @Test
    void retryingDeliveryIsNotClaimedBeforeItsNextAttempt() {
        Organisation organisation = saveOrganisation("Retry schedule tenant");
        saveEmployee(organisation, "RS-1", "retry.schedule@example.com", null, false);
        GreetingOccasion occasion = saveOccasion(organisation, "RETRY_SCHEDULE_DAY", null);
        saveDefault("RETRY_SCHEDULE_DAY", 1, "Hello {{employeeName}}");
        GreetingOccurrence occurrence = saveOccurrence(organisation, occasion);
        deliveryService.prepareDeliveries(occurrence.getId());
        GreetingDelivery delivery = deliveriesFor(organisation, occurrence).get(0);
        GreetingDeliveryClaimData claim = deliveryService.claimForProcessing(
                organisation.getId(), delivery.getId(), Duration.ofMinutes(5));
        assertNotNull(claim);

        assertTrue(deliveryService.scheduleRetry(organisation.getId(), delivery.getId(), claim.claimToken(),
                "RATE_LIMITED", LocalDateTime.now().plusMinutes(10)));
        GreetingDelivery retrying = deliveryRepository.findById(delivery.getId()).orElseThrow();
        assertEquals(GreetingDeliveryStatus.RETRYING, retrying.getStatus());
        assertEquals("RATE_LIMITED", retrying.getFailureCode());
        assertNotNull(retrying.getNextAttemptAt());
        assertNull(retrying.getClaimToken());

        assertNull(deliveryService.claimForProcessing(organisation.getId(), delivery.getId(),
                Duration.ofMinutes(5)));

        assertFalse(deliveryService.scheduleRetry(organisation.getId(), delivery.getId(), "stale-token",
                "RATE_LIMITED", LocalDateTime.now().minusMinutes(1)));
    }

    @Test
    void dueRetryCanBeClaimedAgainWithTheSameSnapshot() {
        Organisation organisation = saveOrganisation("Due retry tenant");
        saveEmployee(organisation, "DR-1", "due.retry@example.com", null, false);
        GreetingOccasion occasion = saveOccasion(organisation, "DUE_RETRY_DAY", null);
        saveDefault("DUE_RETRY_DAY", 1, "Hello {{employeeName}}");
        GreetingOccurrence occurrence = saveOccurrence(organisation, occasion);
        deliveryService.prepareDeliveries(occurrence.getId());
        GreetingDelivery delivery = deliveriesFor(organisation, occurrence).get(0);
        GreetingDeliveryClaimData first = deliveryService.claimForProcessing(
                organisation.getId(), delivery.getId(), Duration.ofMinutes(5));
        assertNotNull(first);
        assertTrue(deliveryService.scheduleRetry(organisation.getId(), delivery.getId(), first.claimToken(),
                "RATE_LIMITED", LocalDateTime.now().minusSeconds(1)));

        GreetingDeliveryClaimData second = deliveryService.claimForProcessing(
                organisation.getId(), delivery.getId(), Duration.ofMinutes(5));

        assertNotNull(second);
        assertEquals(2, second.attemptCount());
        assertEquals(first.templateDefaultId(), second.templateDefaultId());
        assertEquals(first.templateDefaultVersion(), second.templateDefaultVersion());
        assertEquals(first.occasionName(), second.occasionName());
    }

    @Test
    void cancelledOccurrenceLeavesPendingDeliveriesIntactAndUnclaimable() {
        Organisation organisation = saveOrganisation("Cancelled worker tenant");
        saveEmployee(organisation, "CW-1", "cancelled.worker@example.com", null, false);
        GreetingOccasion occasion = saveOccasion(organisation, "CANCELLED_WORKER_DAY", null);
        saveDefault("CANCELLED_WORKER_DAY", 1, "Hello {{employeeName}}");
        GreetingOccurrence occurrence = saveOccurrence(organisation, occasion);
        deliveryService.prepareDeliveries(occurrence.getId());
        GreetingDelivery delivery = deliveriesFor(organisation, occurrence).get(0);

        occurrence.setStatus(GreetingOccurrenceStatus.CANCELLED);
        occurrenceRepository.saveAndFlush(occurrence);

        assertNull(deliveryService.claimForProcessing(organisation.getId(), delivery.getId(),
                Duration.ofMinutes(5)));
        GreetingDelivery preserved = deliveryRepository.findById(delivery.getId()).orElseThrow();
        assertEquals(GreetingDeliveryStatus.PENDING, preserved.getStatus());
        assertNull(preserved.getClaimToken());
        assertEquals(0, preserved.getAttemptCount());

        List<Object[]> eligible = deliveryRepository.findEligibleForClaimRefs(
                EnumSet.of(GreetingDeliveryStatus.PENDING, GreetingDeliveryStatus.RETRYING),
                EnumSet.of(GreetingOccurrenceStatus.PENDING, GreetingOccurrenceStatus.PROCESSING),
                LocalDateTime.now(), LocalDateTime.now(java.time.ZoneOffset.UTC), PageRequest.of(0, 10));
        assertTrue(eligible.stream().noneMatch(row -> delivery.getId().equals(row[1])));
    }

    @Test
    void customSnapshotIsCarriedThroughTheWorkerClaim() {
        Organisation organisation = saveOrganisation("Worker custom tenant");
        saveEmployee(organisation, "WU-1", "worker.custom@example.com", null, false);
        GreetingOccasion occasion = saveOccasion(organisation, "WORKER_CUSTOM_DAY", null);
        overrideRepository.saveAndFlush(GreetingTemplateOverride.builder()
                .organisation(organisation)
                .occasion(occasion)
                .templateMode(GreetingTemplateMode.CUSTOM)
                .customSubject("Saved subject {{employeeName}}")
                .customHtmlBody("<p>Saved body {{organisationName}}</p>")
                .build());
        GreetingOccurrence occurrence = saveOccurrence(organisation, occasion);
        deliveryService.prepareDeliveries(occurrence.getId());
        GreetingDelivery delivery = deliveriesFor(organisation, occurrence).get(0);

        GreetingDeliveryClaimData claim = deliveryService.claimForProcessing(
                organisation.getId(), delivery.getId(), Duration.ofMinutes(5));

        assertNotNull(claim);
        assertEquals(GreetingTemplateMode.CUSTOM, claim.templateMode());
        assertEquals("Saved subject {{employeeName}}", claim.customSubjectSnapshot());
        assertEquals("<p>Saved body {{organisationName}}</p>", claim.customHtmlSnapshot());
        assertNull(claim.templateDefaultId());
    }

    @Test
    void resolvingUnknownRecordsAuditAndStaysTenantScoped() {
        Organisation organisation = saveOrganisation("Resolution tenant");
        Organisation other = saveOrganisation("Resolution other tenant");
        saveEmployee(organisation, "RV-1", "resolution@example.com", null, false);
        GreetingOccasion occasion = saveOccasion(organisation, "RESOLUTION_DAY", null);
        saveDefault("RESOLUTION_DAY", 1, "Hello {{employeeName}}");
        GreetingOccurrence occurrence = saveOccurrence(organisation, occasion);
        deliveryService.prepareDeliveries(occurrence.getId());
        GreetingDelivery delivery = deliveriesFor(organisation, occurrence).get(0);
        GreetingDeliveryClaimData claim = deliveryService.claimForProcessing(
                organisation.getId(), delivery.getId(), Duration.ofMinutes(5));
        assertNotNull(claim);
        assertTrue(deliveryService.complete(organisation.getId(), delivery.getId(), claim.claimToken(),
                DeliveryOutcome.AMBIGUOUS, "SMTP_TRANSPORT_FAILURE"));

        assertThrows(GreetingNotFoundException.class, () -> deliveryService.resolveDelivery(
                other.getId(), delivery.getId(), GreetingDeliveryStatus.SENT, null, "admin@example.com",
                "Provider log review"));
        assertThrows(IllegalArgumentException.class, () -> deliveryService.resolveDelivery(
                organisation.getId(), delivery.getId(), GreetingDeliveryStatus.SENT, null,
                "admin@example.com", " "));

        GreetingDelivery resolved = deliveryService.resolveDelivery(organisation.getId(), delivery.getId(),
                GreetingDeliveryStatus.SENT, null, "admin@example.com", "Provider log review");

        assertEquals(GreetingDeliveryStatus.SENT, resolved.getStatus());
        assertNotNull(resolved.getSentAt());
        assertNull(resolved.getFailureCode());
        assertEquals("admin@example.com", resolved.getResolvedBy());
        assertNotNull(resolved.getResolvedAt());
        assertEquals("Provider log review", resolved.getResolvedReason());
        assertEquals("RV-1", resolved.getEmployee().getFirstName());
        assertThrows(IllegalStateException.class, () -> deliveryService.resolveDelivery(
                organisation.getId(), delivery.getId(), GreetingDeliveryStatus.FAILED, "MANUAL_FAILURE",
                "admin@example.com", "Second resolution"));
    }

    @Test
    void deliveryVisibilityAndCountsAreTenantScoped() {
        Organisation organisation = saveOrganisation("Visibility tenant");
        Organisation other = saveOrganisation("Visibility other tenant");
        saveEmployee(organisation, "VI-1", "visibility.one@example.com", null, false);
        saveEmployee(organisation, "VI-2", "visibility.two@example.com", null, false);
        saveEmployee(other, "VI-3", "visibility.other@example.com", null, false);
        GreetingOccasion occasion = saveOccasion(organisation, "VISIBILITY_DAY", null);
        saveDefault("VISIBILITY_DAY", 1, "Hello {{employeeName}}");
        GreetingOccurrence occurrence = saveOccurrence(organisation, occasion);
        GreetingOccasion otherOccasion = saveOccasion(other, "VISIBILITY_DAY_OTHER", null);
        saveDefault("VISIBILITY_DAY_OTHER", 1, "Hello {{employeeName}}");
        GreetingOccurrence otherOccurrence = saveOccurrence(other, otherOccasion);
        deliveryService.prepareDeliveries(occurrence.getId());
        deliveryService.prepareDeliveries(otherOccurrence.getId());

        List<GreetingDelivery> visible = deliveryRepository.findByOrganisationAndOccurrenceWithEmployee(
                organisation.getId(), occurrence.getId());

        assertEquals(2, visible.size());
        assertTrue(visible.stream().allMatch(delivery -> delivery.getOrganisation().getId()
                .equals(organisation.getId())));
        assertEquals(java.util.Set.of("VI-1", "VI-2"), visible.stream()
                .map(delivery -> delivery.getEmployee().getFirstName())
                .collect(Collectors.toSet()));
        assertEquals(0, deliveryRepository.findByOrganisationAndOccurrenceWithEmployee(
                organisation.getId(), otherOccurrence.getId()).size());

        List<Object[]> counts = deliveryRepository.countByOrganisationIdGroupByStatus(organisation.getId());
        assertEquals(1, counts.size());
        assertEquals(GreetingDeliveryStatus.PENDING, counts.get(0)[0]);
        assertEquals(2L, ((Number) counts.get(0)[1]).longValue());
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
                .status(status == null ? Employee.EmployeeStatus.ACTIVE : status)
                .deleted(deleted)
                .build());
    }

    private GreetingOccasionCatalog saveCatalog(String key) {
        return catalogRepository.saveAndFlush(GreetingOccasionCatalog.builder()
                .occasionKey(key)
                .occasionName(key)
                .defaultRecurrenceType(GreetingRecurrenceType.VARIABLE_ANNUAL_DATE)
                .active(true)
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
        LocalDateTime scheduled = LocalDateTime.now(java.time.ZoneOffset.UTC).minusMinutes(1);
        return occurrenceRepository.saveAndFlush(GreetingOccurrence.builder()
                .organisation(organisation)
                .occasion(occasion)
                .occurrenceYear(scheduled.getYear())
                .scheduledLocalDateTime(scheduled)
                .timezone("UTC")
                .scheduledAtUtc(scheduled)
                .build());
    }

    private GreetingTemplateDefault saveDefault(String key, int version, String subject) {
        return saveDefault(null, key, version, subject);
    }

    private GreetingTemplateDefault saveDefault(GreetingOccasionCatalog catalog, String key, int version,
            String subject) {
        GreetingOccasionCatalog resolvedCatalog = catalog != null ? catalog : saveCatalog(key);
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
