package com.sellspark.SellsHRMS.service.greetings;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.greetings.GreetingDelivery;
import com.sellspark.SellsHRMS.entity.greetings.GreetingDeliveryStatus;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccurrence;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccurrenceStatus;
import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateMode;
import com.sellspark.SellsHRMS.exception.greetings.GreetingNotFoundException;
import com.sellspark.SellsHRMS.repository.EmployeeRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingDeliveryRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingOccurrenceRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class GreetingDeliveryService {

    static final String LEASE_EXPIRED_FAILURE_CODE = "LEASE_EXPIRED";
    static final String MISSING_EMAIL_FAILURE_CODE = "MISSING_EMAIL";
    static final String INVALID_EMAIL_FAILURE_CODE = "INVALID_EMAIL";

    private static final int MAX_FAILURE_CODE_LENGTH = 128;
    private static final EnumSet<GreetingDeliveryStatus> CLAIMABLE_STATUSES = EnumSet.of(
            GreetingDeliveryStatus.PENDING,
            GreetingDeliveryStatus.RETRYING,
            GreetingDeliveryStatus.FAILED);
    private static final EnumSet<GreetingOccurrenceStatus> SENDABLE_OCCURRENCE_STATUSES = EnumSet.of(
            GreetingOccurrenceStatus.PENDING,
            GreetingOccurrenceStatus.PROCESSING);

    private final GreetingOccurrenceRepository occurrenceRepository;
    private final GreetingRecipientResolver recipientResolver;
    private final GreetingTemplateService templateService;
    private final GreetingTemplateRenderer templateRenderer;
    private final GreetingDeliveryRepository deliveryRepository;
    private final GreetingDeliveryWriter deliveryWriter;
    private final EmployeeRepository employeeRepository;
    private final GreetingOrganisationContextService contextService;

    public GreetingDeliveryPreparation prepareDeliveries(Long occurrenceId) {
        GreetingOccurrence occurrence = occurrenceRepository.findWithDetailsById(occurrenceId)
                .orElseThrow(() -> new GreetingNotFoundException("Greeting occurrence not found"));
        return prepare(occurrence);
    }

    public GreetingDeliveryPreparation prepareDeliveriesForAdministrator(UserPrincipal principal, Long occurrenceId) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        GreetingOccurrence occurrence = occurrenceRepository
                .findWithDetailsByIdAndOrganisation_Id(occurrenceId, context.organisation().getId())
                .orElseThrow(() -> new GreetingNotFoundException("Greeting occurrence not found"));
        return prepare(occurrence);
    }

    private GreetingDeliveryPreparation prepare(GreetingOccurrence occurrence) {
        requireDeliveryActivity(occurrence);
        GreetingRecipientResolution resolution = recipientResolver.resolve(occurrence);
        GreetingTemplateService.GreetingTemplateView template = templateService.getSelectionView(
                occurrence.getOrganisation().getId(), occurrence.getOccasion().getId());
        if (template.subject() == null || template.subject().isBlank()
                || template.htmlBody() == null || template.htmlBody().isBlank()) {
            throw new IllegalStateException("No greeting template is configured for this occasion");
        }

        Long organisationId = occurrence.getOrganisation().getId();
        String occasionName = occurrence.getOccasion().getOccasionName();

        List<GreetingDeliveryPreparation.RenderedGreeting> renderedGreetings = new ArrayList<>();
        List<PreparedRecipient> preparedRecipients = new ArrayList<>();
        for (GreetingRecipientResolution.Recipient recipient : resolution.recipients()) {
            Employee employee = requireEmployee(recipient.employeeId(), organisationId);
            GreetingTemplateRenderer.RenderedGreeting greeting = templateRenderer.render(
                    template.subject(),
                    template.htmlBody(),
                    GreetingTemplateContext.forEmployee(
                            employee,
                            organisationId,
                            occurrence.getOrganisation().getName(),
                            occurrence.getOrganisation().getContactEmail(),
                            occurrence.getOrganisation().getTimeZone(),
                            occasionName,
                            null));
            renderedGreetings.add(new GreetingDeliveryPreparation.RenderedGreeting(
                    recipient.employeeId(), greeting.subject(), greeting.htmlBody()));
            preparedRecipients.add(new PreparedRecipient(recipient, employee));
        }

        int createdCount = 0;
        int existingCount = 0;
        for (PreparedRecipient prepared : preparedRecipients) {
            GreetingRecipientResolution.Recipient recipient = prepared.recipient();
            Employee employee = prepared.employee();
            GreetingDelivery delivery = newDelivery(occurrence, employee, GreetingDeliveryStatus.PENDING, null);
            applyTemplateSnapshot(delivery, template);
            if (createIfAbsent(delivery)) {
                createdCount++;
            } else {
                existingCount++;
            }
        }

        int skippedCreatedCount = 0;
        int skippedExistingCount = 0;
        for (GreetingRecipientResolution.SkippedRecipient skipped : resolution.skipped()) {
            Employee employee = requireEmployee(skipped.employeeId(), organisationId);
            String failureCode = skipped.reason() == GreetingRecipientResolution.SkipReason.MISSING_EMAIL
                    ? MISSING_EMAIL_FAILURE_CODE
                    : INVALID_EMAIL_FAILURE_CODE;
            GreetingDelivery delivery = newDelivery(occurrence, employee, GreetingDeliveryStatus.SKIPPED, failureCode);
            if (createIfAbsent(delivery)) {
                skippedCreatedCount++;
            } else {
                skippedExistingCount++;
            }
        }

        return new GreetingDeliveryPreparation(resolution, createdCount, existingCount,
                skippedCreatedCount, skippedExistingCount, List.copyOf(renderedGreetings));
    }

    /**
     * Trusted internal maintenance operation; never exposed through a tenant API.
     * Expired leases are quarantined as UNKNOWN because the send outcome is ambiguous.
     */
    @Transactional
    public int recoverExpiredLeases(LocalDateTime now) {
        if (now == null) {
            throw new IllegalArgumentException("Recovery timestamp is required");
        }
        return deliveryRepository.expireLeases(
                GreetingDeliveryStatus.UNKNOWN,
                LEASE_EXPIRED_FAILURE_CODE,
                GreetingDeliveryStatus.PROCESSING,
                now);
    }

    @Transactional
    public Optional<GreetingDeliveryClaim> claim(Long organisationId, Long deliveryId, Duration lease) {
        if (organisationId == null || deliveryId == null) {
            return Optional.empty();
        }
        if (lease == null || lease.isZero() || lease.isNegative()) {
            throw new IllegalArgumentException("Claim lease must be positive");
        }
        String claimToken = UUID.randomUUID().toString();
        LocalDateTime now = LocalDateTime.now();
        int claimed = deliveryRepository.claim(
                organisationId,
                deliveryId,
                GreetingDeliveryStatus.PROCESSING,
                CLAIMABLE_STATUSES,
                SENDABLE_OCCURRENCE_STATUSES,
                claimToken,
                now,
                LocalDateTime.now(ZoneOffset.UTC),
                now.plus(lease));
        if (claimed != 1) {
            return Optional.empty();
        }
        return deliveryRepository.findByIdAndOrganisation_Id(deliveryId, organisationId)
                .map(delivery -> new GreetingDeliveryClaim(delivery, claimToken));
    }

    /**
     * Claim a delivery for worker processing and return a snapshot of all data
     * needed to render and send, read within the same transaction. The claim
     * transaction commits before the SMTP send, so no database transaction is
     * held open during network calls.
     * <p>
     * Only PENDING and RETRYING deliveries are claimable by the worker. FAILED
     * deliveries are terminal and are never re-claimed.
     */
    @Transactional
    public GreetingDeliveryClaimData claimForProcessing(Long organisationId, Long deliveryId,
            Duration lease) {
        if (organisationId == null || deliveryId == null) {
            return null;
        }
        if (lease == null || lease.isZero() || lease.isNegative()) {
            throw new IllegalArgumentException("Claim lease must be positive");
        }
        String claimToken = UUID.randomUUID().toString();
        LocalDateTime now = LocalDateTime.now();
        int claimed = deliveryRepository.claim(
                organisationId,
                deliveryId,
                GreetingDeliveryStatus.PROCESSING,
                workerClaimableStatuses(),
                SENDABLE_OCCURRENCE_STATUSES,
                claimToken,
                now,
                LocalDateTime.now(ZoneOffset.UTC),
                now.plus(lease));
        if (claimed != 1) {
            return null;
        }
        GreetingDelivery delivery = deliveryRepository.findWithOccasionAndCatalogForClaim(
                deliveryId, organisationId)
                .orElseThrow(() -> new GreetingNotFoundException("Greeting delivery not found"));
        return new GreetingDeliveryClaimData(
                delivery.getId(),
                claimToken,
                delivery.getEmployee().getId(),
                delivery.getTemplateMode(),
                delivery.getCustomSubjectSnapshot(),
                delivery.getCustomHtmlSnapshot(),
                delivery.getTemplateDefaultId(),
                delivery.getTemplateDefaultVersion(),
                delivery.getOccurrence().getOccasion().getOccasionKey(),
                delivery.getOrganisation().getName(),
                delivery.getOccurrence().getOccasion().getOccasionName(),
                delivery.getOrganisation().getContactEmail(),
                delivery.getOrganisation().getTimeZone(),
                delivery.getAttemptCount());
    }

    /**
     * Schedules a bounded retry for a claim whose outcome is definitely not sent.
     * Releasing the claim token and setting nextAttemptAt in one atomic update
     * ensures no competing worker can claim it before the backoff elapses.
     */
    @Transactional
    public boolean scheduleRetry(Long organisationId, Long deliveryId, String claimToken,
            String failureCode, LocalDateTime nextAttemptAt) {
        if (organisationId == null || deliveryId == null || claimToken == null || claimToken.isBlank()
                || nextAttemptAt == null) {
            throw new IllegalArgumentException(
                    "Organisation, delivery, claim token, and next attempt are required");
        }
        validateFailureCode(failureCode);
        return deliveryRepository.completeAndScheduleRetry(
                organisationId,
                deliveryId,
                GreetingDeliveryStatus.RETRYING,
                GreetingDeliveryStatus.PROCESSING,
                failureCode,
                nextAttemptAt,
                claimToken,
                LocalDateTime.now()) == 1;
    }

    private static java.util.Set<GreetingDeliveryStatus> workerClaimableStatuses() {
        return java.util.EnumSet.of(GreetingDeliveryStatus.PENDING, GreetingDeliveryStatus.RETRYING);
    }

    @Transactional
    public boolean complete(Long organisationId, Long deliveryId, String claimToken,
            DeliveryOutcome outcome, String failureCode) {
        if (organisationId == null || deliveryId == null || claimToken == null || claimToken.isBlank()) {
            throw new IllegalArgumentException("Organisation, delivery and claim token are required");
        }
        if (outcome == null) {
            throw new IllegalArgumentException("Delivery outcome is required");
        }
        if (outcome != DeliveryOutcome.SENT) {
            validateFailureCode(failureCode);
        }
        LocalDateTime now = LocalDateTime.now();
        int updated = switch (outcome) {
            case SENT -> deliveryRepository.completeSuccessfully(
                    organisationId,
                    deliveryId,
                    GreetingDeliveryStatus.SENT,
                    GreetingDeliveryStatus.PROCESSING,
                    claimToken,
                    now);
            case DEFINITELY_NOT_SENT -> deliveryRepository.completeUnsuccessfully(
                    organisationId,
                    deliveryId,
                    GreetingDeliveryStatus.FAILED,
                    GreetingDeliveryStatus.PROCESSING,
                    claimToken,
                    failureCode,
                    now);
            case AMBIGUOUS -> deliveryRepository.completeUnsuccessfully(
                    organisationId,
                    deliveryId,
                    GreetingDeliveryStatus.UNKNOWN,
                    GreetingDeliveryStatus.PROCESSING,
                    claimToken,
                    failureCode,
                    now);
        };
        return updated == 1;
    }

    /**
     * Manual review operation: resolves a quarantined UNKNOWN delivery to SENT or
     * FAILED. Tenant-scoped and organisation-admin authorized. Records who
     * performed the action, when, and why. UNKNOWN is never made claimable.
     */
    @Transactional
    public GreetingDelivery resolveDelivery(Long organisationId, Long deliveryId,
            GreetingDeliveryStatus target, String failureCode, String resolvedBy, String reason) {
        if (organisationId == null || deliveryId == null || target == null
                || resolvedBy == null || resolvedBy.isBlank()) {
            throw new IllegalArgumentException(
                    "Organisation, delivery, target status, and resolved-by are required");
        }
        if (target != GreetingDeliveryStatus.SENT && target != GreetingDeliveryStatus.FAILED) {
            throw new IllegalArgumentException("UNKNOWN can only be resolved to SENT or FAILED");
        }
        if (target == GreetingDeliveryStatus.FAILED) {
            validateFailureCode(failureCode);
        }
        if (reason == null || reason.isBlank() || reason.length() > 500) {
            throw new IllegalArgumentException("A resolution reason of 1-500 characters is required");
        }
        GreetingDelivery delivery = deliveryRepository
                .findWithEmployeeByIdAndOrganisation_Id(deliveryId, organisationId)
                .orElseThrow(() -> new GreetingNotFoundException("Greeting delivery not found"));
        if (delivery.getStatus() != GreetingDeliveryStatus.UNKNOWN) {
            throw new IllegalStateException("Only UNKNOWN deliveries can be manually resolved");
        }
        delivery.transitionTo(target, failureCode);
        delivery.setResolvedBy(resolvedBy);
        delivery.setResolvedAt(LocalDateTime.now());
        delivery.setResolvedReason(reason);
        return deliveryRepository.save(delivery);
    }

    @Transactional
    public GreetingDelivery transition(Long organisationId, Long deliveryId,
            GreetingDeliveryStatus target, String failureCode) {
        if (target == GreetingDeliveryStatus.PROCESSING) {
            throw new IllegalStateException("Use claim() to start processing a greeting delivery");
        }
        if (target == GreetingDeliveryStatus.FAILED || target == GreetingDeliveryStatus.SKIPPED
                || target == GreetingDeliveryStatus.UNKNOWN) {
            validateFailureCode(failureCode);
        }
        GreetingDelivery delivery = deliveryRepository.findByIdAndOrganisation_Id(deliveryId, organisationId)
                .orElseThrow(() -> new GreetingNotFoundException("Greeting delivery not found"));
        delivery.transitionTo(target, failureCode);
        return deliveryRepository.save(delivery);
    }

    private boolean createIfAbsent(GreetingDelivery delivery) {
        try {
            return deliveryWriter.createIfAbsent(delivery);
        } catch (DataIntegrityViolationException exception) {
            if (!deliveryWriter.existsAfterConflict(delivery)) {
                throw exception;
            }
            return false;
        }
    }

    private Employee requireEmployee(Long employeeId, Long organisationId) {
        return employeeRepository.findWithGreetingDetailsByIdAndOrganisationId(employeeId, organisationId)
                .orElseThrow(() -> new IllegalStateException(
                        "Resolved greeting recipient no longer belongs to the occurrence organisation"));
    }

    private static GreetingDelivery newDelivery(GreetingOccurrence occurrence, Employee employee,
            GreetingDeliveryStatus status, String failureCode) {
        return GreetingDelivery.builder()
                .organisation(occurrence.getOrganisation())
                .occurrence(occurrence)
                .employee(employee)
                .status(status)
                .failureCode(failureCode)
                .build();
    }

    private static void applyTemplateSnapshot(GreetingDelivery delivery,
            GreetingTemplateService.GreetingTemplateView template) {
        if ("CUSTOM".equals(template.mode())) {
            delivery.setTemplateMode(GreetingTemplateMode.CUSTOM);
            delivery.setCustomSubjectSnapshot(template.subject());
            delivery.setCustomHtmlSnapshot(template.htmlBody());
            return;
        }
        delivery.setTemplateMode(GreetingTemplateMode.DEFAULT);
        delivery.setTemplateDefaultId(template.defaultTemplateId());
        delivery.setTemplateDefaultVersion(template.defaultTemplateVersion());
    }

    private static void requireDeliveryActivity(GreetingOccurrence occurrence) {
        if (!occurrence.getStatus().allowsDeliveryActivity()) {
            throw new IllegalStateException("Greeting occurrence status " + occurrence.getStatus()
                    + " does not allow delivery preparation");
        }
    }

    private static void validateFailureCode(String failureCode) {
        if (failureCode == null || failureCode.isBlank() || failureCode.length() > MAX_FAILURE_CODE_LENGTH) {
            throw new IllegalArgumentException("A failure code of 1-128 characters is required for unsuccessful outcomes");
        }
    }

    public record GreetingDeliveryClaim(GreetingDelivery delivery, String claimToken) {
    }

    /**
     * Snapshot of delivery data read within the claim transaction, so SMTP
     * sending happens outside any database transaction.
     */
    public record GreetingDeliveryClaimData(Long deliveryId, String claimToken, Long employeeId,
            GreetingTemplateMode templateMode, String customSubjectSnapshot, String customHtmlSnapshot,
            Long templateDefaultId, Integer templateDefaultVersion, String occasionKey,
            String organisationName, String occasionName, String organisationEmail, String organisationTimeZone,
            Integer attemptCount) {
    }

    private record PreparedRecipient(GreetingRecipientResolution.Recipient recipient, Employee employee) {
    }

    public enum DeliveryOutcome {
        /** Sender confirmed the message was accepted. */
        SENT,
        /** Sender proved the message was not accepted; safe to retry later. */
        DEFINITELY_NOT_SENT,
        /** The provider may already have accepted the message; manual review only. */
        AMBIGUOUS
    }
}
