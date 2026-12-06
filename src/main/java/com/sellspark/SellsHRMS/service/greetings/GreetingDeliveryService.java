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
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccasion;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccurrence;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccurrenceStatus;
import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateAudience;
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

    /**
     * Prepares deliveries for an occurrence. Employee-scoped occurrences fan out to
     * PERSONAL (the subject) and, when a TEAM template exists, TEAM (colleagues).
     * Organisation-wide occurrences keep the legacy organisation audience.
     */
    public GreetingDeliveryPreparation prepareDeliveries(Long occurrenceId) {
        GreetingOccurrence occurrence = occurrenceRepository.findWithDetailsById(occurrenceId)
                .orElseThrow(() -> new GreetingNotFoundException("Greeting occurrence not found"));
        if (occurrence.getSubjectEmployeeId() == null) {
            return prepare(occurrence, GreetingTemplateAudience.ORGANISATION, null);
        }
        return prepareEmployeeOccurrence(occurrence);
    }

    public GreetingDeliveryPreparation prepareDeliveriesForAdministrator(UserPrincipal principal, Long occurrenceId) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        GreetingOccurrence occurrence = occurrenceRepository
                .findWithDetailsByIdAndOrganisation_Id(occurrenceId, context.organisation().getId())
                .orElseThrow(() -> new GreetingNotFoundException("Greeting occurrence not found"));
        if (occurrence.getSubjectEmployeeId() == null) {
            return prepare(occurrence, GreetingTemplateAudience.PERSONAL, null);
        }
        return prepareEmployeeOccurrence(occurrence);
    }

    private GreetingDeliveryPreparation prepareEmployeeOccurrence(GreetingOccurrence occurrence) {
        Long subjectEmployeeId = occurrence.getSubjectEmployeeId();
        GreetingDeliveryPreparation personal = prepare(
                occurrence, GreetingTemplateAudience.PERSONAL, subjectEmployeeId);

        GreetingTemplateService.GreetingTemplateView teamTemplate = templateService
                .getSelectionViewForAudience(occurrence.getOrganisation().getId(),
                        occurrence.getOccasion().getId(), GreetingTemplateAudience.TEAM);
        boolean hasTeamTemplate = teamTemplate.subject() != null && !teamTemplate.subject().isBlank()
                && teamTemplate.htmlBody() != null && !teamTemplate.htmlBody().isBlank();
        if (!hasTeamTemplate) {
            return personal;
        }
        return mergePreparations(personal,
                prepare(occurrence, GreetingTemplateAudience.TEAM, subjectEmployeeId));
    }

    /**
     * Prepares deliveries for an occurrence with a specific audience and optional subject employee.
     */
    public GreetingDeliveryPreparation prepareDeliveries(Long occurrenceId, GreetingTemplateAudience audience,
            Long subjectEmployeeId) {
        GreetingOccurrence occurrence = occurrenceRepository.findWithDetailsById(occurrenceId)
                .orElseThrow(() -> new GreetingNotFoundException("Greeting occurrence not found"));
        return prepare(occurrence, audience, subjectEmployeeId);
    }

    private GreetingDeliveryPreparation prepare(GreetingOccurrence occurrence,
            GreetingTemplateAudience audience, Long subjectEmployeeId) {
        requireDeliveryActivity(occurrence);
        GreetingRecipientResolution resolution = recipientResolver.resolve(occurrence, audience, subjectEmployeeId);
        GreetingTemplateService.GreetingTemplateView template = templateService.getSelectionViewForAudience(
                occurrence.getOrganisation().getId(), occurrence.getOccasion().getId(), audience);
        if (template.subject() == null || template.subject().isBlank()
                || template.htmlBody() == null || template.htmlBody().isBlank()) {
            throw new IllegalStateException("No greeting template is configured for audience: " + audience);
        }

        Long organisationId = occurrence.getOrganisation().getId();
        String occasionName = occurrence.getOccasion().getOccasionName();
        GreetingOccasion occasion = occurrence.getOccasion();

        List<GreetingDeliveryPreparation.RenderedGreeting> renderedGreetings = new ArrayList<>();
        List<PreparedRecipient> preparedRecipients = new ArrayList<>();
        Employee fixedSubject = null;
        if (audience != GreetingTemplateAudience.PERSONAL && subjectEmployeeId != null) {
            fixedSubject = requireEmployee(subjectEmployeeId, organisationId);
        }
        for (GreetingRecipientResolution.Recipient recipient : resolution.recipients()) {
            Employee employee = requireEmployee(recipient.employeeId(), organisationId);
            Employee subjectEmployee = audience == GreetingTemplateAudience.PERSONAL ? employee : fixedSubject;
            boolean isSubject = subjectEmployee != null && subjectEmployee.getId().equals(employee.getId());
            GreetingTemplateRenderer.RenderedGreeting greeting = templateRenderer.render(
                    template.subject(),
                    template.htmlBody(),
                    GreetingTemplateContext.forEmployeeWithAudience(
                            employee,
                            organisationId,
                            occurrence.getOrganisation().getName(),
                            occurrence.getOrganisation().getContactEmail(),
                            occurrence.getOrganisation().getTimeZone(),
                            occasionName,
                            subjectEmployee,
                            employee,
                            null));
            renderedGreetings.add(new GreetingDeliveryPreparation.RenderedGreeting(
                    recipient.employeeId(), greeting.subject(), greeting.htmlBody()));
            preparedRecipients.add(new PreparedRecipient(recipient, employee, isSubject));
        }

        int createdCount = 0;
        int existingCount = 0;
        for (PreparedRecipient prepared : preparedRecipients) {
            GreetingRecipientResolution.Recipient recipient = prepared.recipient();
            Employee employee = prepared.employee();
            GreetingDelivery delivery = newDelivery(occurrence, employee, audience,
                    prepared.isSubjectEmployee(), GreetingDeliveryStatus.PENDING, null);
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
            GreetingDelivery delivery = newDelivery(occurrence, employee, audience,
                    false, GreetingDeliveryStatus.SKIPPED, failureCode);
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
     * Prepares both PERSONAL (subject) and TEAM (colleagues) deliveries for a birthday/anniversary
     * occurrence. The subject employee is resolved from the occasion's associated employee if known,
     * otherwise all active employees are treated as TEAM recipients.
     */
    public GreetingDeliveryPreparation prepareAllAudiences(Long occurrenceId, Long subjectEmployeeId) {
        GreetingOccurrence occurrence = occurrenceRepository.findWithDetailsById(occurrenceId)
                .orElseThrow(() -> new GreetingNotFoundException("Greeting occurrence not found"));
        return prepareEmployeeOccurrence(occurrence);
    }

    private GreetingDeliveryPreparation mergePreparations(GreetingDeliveryPreparation personal,
            GreetingDeliveryPreparation team) {
        List<GreetingDeliveryPreparation.RenderedGreeting> allRendered = new ArrayList<>();
        allRendered.addAll(personal.renderedGreetings());
        allRendered.addAll(team.renderedGreetings());

        return new GreetingDeliveryPreparation(
                personal.recipients(),
                personal.createdCount() + team.createdCount(),
                personal.existingCount() + team.existingCount(),
                personal.skippedCreatedCount() + team.skippedCreatedCount(),
                personal.skippedExistingCount() + team.skippedExistingCount(),
                List.copyOf(allRendered));
    }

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
                delivery.getAudience() == null ? GreetingTemplateAudience.PERSONAL : delivery.getAudience(),
                delivery.getOccurrence().getSubjectEmployeeId(),
                delivery.getOccurrence().getOccasion().getOccasionKey(),
                delivery.getOrganisation().getName(),
                delivery.getOccurrence().getOccasion().getOccasionName(),
                delivery.getOrganisation().getContactEmail(),
                delivery.getOrganisation().getTimeZone(),
                delivery.getAttemptCount());
    }

    /**
     * Schedules a bounded retry for a delivery still owned by {@code claimToken}.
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
            GreetingTemplateAudience audience, boolean isSubjectEmployee,
            GreetingDeliveryStatus status, String failureCode) {
        return GreetingDelivery.builder()
                .organisation(occurrence.getOrganisation())
                .occurrence(occurrence)
                .employee(employee)
                .audience(audience)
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
                    + " does not allow delivery activity");
        }
    }

    private static void validateFailureCode(String failureCode) {
        if (failureCode == null || failureCode.isBlank() || failureCode.length() > MAX_FAILURE_CODE_LENGTH) {
            throw new IllegalArgumentException("A failure code of 1-128 characters is required for unsuccessful outcomes");
        }
    }

    public record GreetingDeliveryClaim(GreetingDelivery delivery, String claimToken) {
    }

    public record GreetingDeliveryClaimData(Long deliveryId, String claimToken, Long employeeId,
            GreetingTemplateMode templateMode, String customSubjectSnapshot, String customHtmlSnapshot,
            Long templateDefaultId, Integer templateDefaultVersion, GreetingTemplateAudience audience,
            Long subjectEmployeeId, String occasionKey, String organisationName, String occasionName, String organisationEmail,
            String organisationTimeZone, Integer attemptCount) {
    }

    private record PreparedRecipient(GreetingRecipientResolution.Recipient recipient, Employee employee,
            boolean isSubjectEmployee) {
    }

    public enum DeliveryOutcome {
        SENT,
        DEFINITELY_NOT_SENT,
        AMBIGUOUS
    }
}
