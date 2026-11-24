package com.sellspark.SellsHRMS.greetings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.greetings.GreetingDelivery;
import com.sellspark.SellsHRMS.entity.greetings.GreetingDeliveryStatus;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccasion;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccurrence;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccurrenceStatus;
import com.sellspark.SellsHRMS.entity.greetings.GreetingRecurrenceType;
import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateMode;
import com.sellspark.SellsHRMS.exception.greetings.GreetingNotFoundException;
import com.sellspark.SellsHRMS.notification.util.AesEncryptionUtil;
import com.sellspark.SellsHRMS.repository.EmployeeRepository;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingDeliveryRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingOccasionRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingOccurrenceRepository;
import com.sellspark.SellsHRMS.service.greetings.GreetingDeliveryService;
import com.sellspark.SellsHRMS.service.greetings.GreetingDeliveryService.DeliveryOutcome;
import com.sellspark.SellsHRMS.service.greetings.GreetingDeliveryService.GreetingDeliveryClaimData;
import com.sellspark.SellsHRMS.service.greetings.GreetingDeliveryWriter;
import com.sellspark.SellsHRMS.service.greetings.GreetingOrganisationContextService;
import com.sellspark.SellsHRMS.service.greetings.GreetingRecipientResolver;
import com.sellspark.SellsHRMS.service.greetings.GreetingTemplateRenderer;
import com.sellspark.SellsHRMS.service.greetings.GreetingTemplateService;

/**
 * Real-MySQL gate for Phase 3.3 worker claim, retry, quarantine, resolution
 * and tenant-isolation semantics. Run explicitly against the dev MySQL
 * container; it applies pending Flyway migrations and validates the schema.
 */
@DataJpaTest(properties = {
        "spring.flyway.enabled=true",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.jpa.show-sql=false"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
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
class GreetingDeliveryWorkerMySqlConcurrencyTest {

    private static final String RUN_ID = UUID.randomUUID().toString().substring(0, 8);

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
    private GreetingOccurrenceRepository occurrenceRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final List<Long> createdOrganisationIds = new ArrayList<>();

    @AfterEach
    void removeOnlyRowsCreatedByThisTest() {
        if (createdOrganisationIds.isEmpty()) {
            return;
        }
        String ids = createdOrganisationIds.stream().map(String::valueOf)
                .collect(java.util.stream.Collectors.joining(","));
        jdbcTemplate.update("delete from tbl_greeting_deliveries where organisation_id in (" + ids + ")");
        jdbcTemplate.update("delete from tbl_greeting_occurrences where organisation_id in (" + ids + ")");
        jdbcTemplate.update("delete from tbl_greeting_occasions where organisation_id in (" + ids + ")");
        jdbcTemplate.update("delete from tbl_employee where organisation_id in (" + ids + ")");
        jdbcTemplate.update("delete from tbl_organisation where id in (" + ids + ")");
        createdOrganisationIds.clear();
    }

    @Test
    void concurrentWorkerClaimsHaveExactlyOneOwner() throws Exception {
        Organisation organisation = saveOrganisation("Concurrent claim tenant");
        GreetingDelivery delivery = saveDelivery(organisation, "CC-1", "concurrent.claim@example.com",
                GreetingDeliveryStatus.PENDING);
        CyclicBarrier start = new CyclicBarrier(2);
        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            Future<GreetingDeliveryClaimData> first = executor.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return deliveryService.claimForProcessing(organisation.getId(), delivery.getId(),
                        Duration.ofMinutes(5));
            });
            Future<GreetingDeliveryClaimData> second = executor.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return deliveryService.claimForProcessing(organisation.getId(), delivery.getId(),
                        Duration.ofMinutes(5));
            });

            List<GreetingDeliveryClaimData> claims = new ArrayList<>();
            claims.add(first.get(30, TimeUnit.SECONDS));
            claims.add(second.get(30, TimeUnit.SECONDS));

            assertEquals(1, claims.stream().filter(java.util.Objects::nonNull).count());
            GreetingDelivery claimed = deliveryRepository.findById(delivery.getId()).orElseThrow();
            assertEquals(GreetingDeliveryStatus.PROCESSING, claimed.getStatus());
            assertEquals(1, claimed.getAttemptCount());
            assertNotNull(claimed.getClaimToken());
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void tenantCannotClaimOrCompleteAnotherOrganisationsDelivery() {
        Organisation owner = saveOrganisation("Claim owner tenant");
        Organisation other = saveOrganisation("Claim other tenant");
        GreetingDelivery delivery = saveDelivery(owner, "TO-1", "tenant.owner@example.com",
                GreetingDeliveryStatus.PENDING);

        assertNull(deliveryService.claimForProcessing(other.getId(), delivery.getId(), Duration.ofMinutes(5)));

        GreetingDeliveryClaimData claim = deliveryService.claimForProcessing(owner.getId(), delivery.getId(),
                Duration.ofMinutes(5));
        assertNotNull(claim);
        assertFalse(deliveryService.complete(other.getId(), delivery.getId(), claim.claimToken(),
                DeliveryOutcome.SENT, null));
        assertEquals(GreetingDeliveryStatus.PROCESSING,
                deliveryRepository.findById(delivery.getId()).orElseThrow().getStatus());
        assertTrue(deliveryService.complete(owner.getId(), delivery.getId(), claim.claimToken(),
                DeliveryOutcome.SENT, null));
    }

    @Test
    void cancelledOccurrenceKeepsPendingRowsIntactAndUnclaimable() {
        Organisation organisation = saveOrganisation("Cancelled claim tenant");
        GreetingDelivery delivery = saveDelivery(organisation, "CX-1", "cancelled.claim@example.com",
                GreetingDeliveryStatus.PENDING);
        GreetingOccurrence occurrence = occurrenceRepository.findById(delivery.getOccurrence().getId())
                .orElseThrow();
        occurrence.setStatus(GreetingOccurrenceStatus.CANCELLED);
        occurrenceRepository.saveAndFlush(occurrence);

        assertNull(deliveryService.claimForProcessing(organisation.getId(), delivery.getId(),
                Duration.ofMinutes(5)));
        GreetingDelivery preserved = deliveryRepository.findById(delivery.getId()).orElseThrow();
        assertEquals(GreetingDeliveryStatus.PENDING, preserved.getStatus());
        assertEquals(0, preserved.getAttemptCount());
        assertNull(preserved.getClaimToken());

        List<Object[]> eligible = deliveryRepository.findEligibleForClaimRefs(
                EnumSet.of(GreetingDeliveryStatus.PENDING, GreetingDeliveryStatus.RETRYING),
                EnumSet.of(GreetingOccurrenceStatus.PENDING, GreetingOccurrenceStatus.PROCESSING),
                LocalDateTime.now(), LocalDateTime.now(java.time.ZoneOffset.UTC), PageRequest.of(0, 10));
        assertTrue(eligible.stream().noneMatch(row -> delivery.getId().equals(row[1])));
    }

    @Test
    void retryIsBlockedUntilNextAttemptAndThenReclaimable() {
        Organisation organisation = saveOrganisation("Retry claim tenant");
        GreetingDelivery delivery = saveDelivery(organisation, "RT-1", "retry.claim@example.com",
                GreetingDeliveryStatus.PENDING);
        GreetingDeliveryClaimData claim = deliveryService.claimForProcessing(organisation.getId(),
                delivery.getId(), Duration.ofMinutes(5));
        assertNotNull(claim);

        assertTrue(deliveryService.scheduleRetry(organisation.getId(), delivery.getId(), claim.claimToken(),
                "RATE_LIMITED", LocalDateTime.now().plusMinutes(10)));
        GreetingDelivery retrying = deliveryRepository.findById(delivery.getId()).orElseThrow();
        assertEquals(GreetingDeliveryStatus.RETRYING, retrying.getStatus());
        assertNotNull(retrying.getNextAttemptAt());
        assertNull(deliveryService.claimForProcessing(organisation.getId(), delivery.getId(),
                Duration.ofMinutes(5)));

        int updated = jdbcTemplate.update(
                "update tbl_greeting_deliveries set next_attempt_at = DATE_SUB(UTC_TIMESTAMP(), INTERVAL 1 MINUTE) where id = ?",
                delivery.getId());
        assertEquals(1, updated);
        java.util.Map<String, Object> retryRow = jdbcTemplate.queryForMap(
                "select status, next_attempt_at, claim_expires_at, claim_token, organisation_id from tbl_greeting_deliveries where id = ?",
                delivery.getId());
        assertEquals("RETRYING", retryRow.get("status"));
        assertNull(retryRow.get("claim_expires_at"));
        assertNull(retryRow.get("claim_token"));
        assertEquals(organisation.getId(), ((Number) retryRow.get("organisation_id")).longValue());
        assertTrue(((LocalDateTime) retryRow.get("next_attempt_at"))
                .isBefore(LocalDateTime.now()));
        java.util.Map<String, Object> occurrenceRow = jdbcTemplate.queryForMap(
                "select status from tbl_greeting_occurrences where organisation_id = ?",
                organisation.getId());
        assertEquals("PENDING", occurrenceRow.get("status"));

        GreetingDeliveryClaimData second = deliveryService.claimForProcessing(organisation.getId(),
                delivery.getId(), Duration.ofMinutes(5));
        assertNotNull(second);
        assertEquals(2, second.attemptCount());
        assertEquals(claim.customSubjectSnapshot(), second.customSubjectSnapshot());
        assertEquals(claim.customHtmlSnapshot(), second.customHtmlSnapshot());
    }

    @Test
    void unknownAndTerminalFailuresAreNeverAutomaticallyClaimed() {
        Organisation organisation = saveOrganisation("Quarantine claim tenant");
        GreetingDelivery unknown = saveDelivery(organisation, "UN-1", "unknown.claim@example.com",
                GreetingDeliveryStatus.UNKNOWN);
        GreetingDelivery failed = saveDelivery(organisation, "FA-1", "failed.claim@example.com",
                GreetingDeliveryStatus.FAILED);
        GreetingDelivery skipped = saveDelivery(organisation, "SK-1", "skipped.claim@example.com",
                GreetingDeliveryStatus.SKIPPED);

        assertNull(deliveryService.claimForProcessing(organisation.getId(), unknown.getId(),
                Duration.ofMinutes(5)));
        assertNull(deliveryService.claimForProcessing(organisation.getId(), failed.getId(),
                Duration.ofMinutes(5)));
        assertNull(deliveryService.claimForProcessing(organisation.getId(), skipped.getId(),
                Duration.ofMinutes(5)));
    }

    @Test
    void expiredLeaseIsQuarantinedAndNeverClaimedAgain() {
        Organisation organisation = saveOrganisation("Lease claim tenant");
        GreetingDelivery delivery = saveDelivery(organisation, "LE-1", "lease.claim@example.com",
                GreetingDeliveryStatus.PENDING);
        GreetingDeliveryClaimData claim = deliveryService.claimForProcessing(organisation.getId(),
                delivery.getId(), Duration.ofSeconds(1));
        assertNotNull(claim);

        int recovered = deliveryService.recoverExpiredLeases(LocalDateTime.now().plusSeconds(2));

        assertEquals(1, recovered);
        GreetingDelivery quarantined = deliveryRepository.findById(delivery.getId()).orElseThrow();
        assertEquals(GreetingDeliveryStatus.UNKNOWN, quarantined.getStatus());
        assertEquals("LEASE_EXPIRED", quarantined.getFailureCode());
        assertNull(quarantined.getClaimToken());
        assertNull(deliveryService.claimForProcessing(organisation.getId(), delivery.getId(),
                Duration.ofMinutes(5)));
        assertFalse(deliveryService.complete(organisation.getId(), delivery.getId(), claim.claimToken(),
                DeliveryOutcome.SENT, null));
    }

    @Test
    void unknownResolutionIsAuditedAndTenantScoped() {
        Organisation organisation = saveOrganisation("Resolve claim tenant");
        Organisation other = saveOrganisation("Resolve other tenant");
        GreetingDelivery delivery = saveDelivery(organisation, "RE-1", "resolve.claim@example.com",
                GreetingDeliveryStatus.PENDING);
        GreetingDeliveryClaimData claim = deliveryService.claimForProcessing(organisation.getId(),
                delivery.getId(), Duration.ofMinutes(5));
        assertNotNull(claim);
        assertTrue(deliveryService.complete(organisation.getId(), delivery.getId(), claim.claimToken(),
                DeliveryOutcome.AMBIGUOUS, "SMTP_TRANSPORT_FAILURE"));

        assertThrows(GreetingNotFoundException.class, () -> deliveryService.resolveDelivery(
                other.getId(), delivery.getId(), GreetingDeliveryStatus.SENT, null,
                "admin@example.com", "Provider log review"));

        GreetingDelivery resolved = deliveryService.resolveDelivery(organisation.getId(), delivery.getId(),
                GreetingDeliveryStatus.SENT, null, "admin@example.com", "Provider log review");

        assertEquals(GreetingDeliveryStatus.SENT, resolved.getStatus());
        assertEquals("admin@example.com", resolved.getResolvedBy());
        assertNotNull(resolved.getResolvedAt());
        assertEquals("Provider log review", resolved.getResolvedReason());
        assertEquals("RE-1", resolved.getEmployee().getFirstName());
        assertThrows(IllegalStateException.class, () -> deliveryService.resolveDelivery(
                organisation.getId(), delivery.getId(), GreetingDeliveryStatus.FAILED, "MANUAL_FAILURE",
                "admin@example.com", "Second resolution"));
    }

    private Organisation saveOrganisation(String name) {
        Organisation organisation = organisationRepository.saveAndFlush(Organisation.builder()
                .name(name + " " + RUN_ID)
                .timeZone("UTC")
                .isActive(true)
                .build());
        createdOrganisationIds.add(organisation.getId());
        return organisation;
    }

    private GreetingDelivery saveDelivery(Organisation organisation, String code, String email,
            GreetingDeliveryStatus status) {
        Employee employee = employeeRepository.saveAndFlush(Employee.builder()
                .organisation(organisation)
                .employeeCode(code + "-" + RUN_ID)
                .firstName(code)
                .lastName("Employee")
                .email(code + "-" + RUN_ID + "@example.test")
                .employmentType(Employee.EmploymentType.FULLTIME)
                .status(Employee.EmployeeStatus.ACTIVE)
                .deleted(false)
                .build());
        GreetingOccasion occasion = occasionRepository.saveAndFlush(GreetingOccasion.builder()
                .organisation(organisation)
                .occasionKey("WORKER_" + code + "_" + RUN_ID)
                .occasionName(code)
                .enabled(true)
                .recurrenceType(GreetingRecurrenceType.VARIABLE_ANNUAL_DATE)
                .timezone("UTC")
                .build());
        LocalDateTime scheduled = LocalDateTime.now(java.time.ZoneOffset.UTC).minusMinutes(1);
        GreetingOccurrence occurrence = occurrenceRepository.saveAndFlush(GreetingOccurrence.builder()
                .organisation(organisation)
                .occasion(occasion)
                .occurrenceYear(scheduled.getYear())
                .scheduledLocalDateTime(scheduled)
                .timezone("UTC")
                .scheduledAtUtc(scheduled)
                .build());
        return deliveryRepository.saveAndFlush(GreetingDelivery.builder()
                .organisation(organisation)
                .occurrence(occurrence)
                .employee(employee)
                .status(status)
                .templateMode(GreetingTemplateMode.CUSTOM)
                .customSubjectSnapshot("Subject {{employeeName}}")
                .customHtmlSnapshot("<p>Body {{organisationName}}</p>")
                .build());
    }
}
