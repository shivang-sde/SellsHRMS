package com.sellspark.SellsHRMS.service.greetings;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.greetings.GreetingDeliveryStatus;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccurrence;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccurrenceStatus;
import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateMode;
import com.sellspark.SellsHRMS.repository.EmployeeRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingDeliveryRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingOccurrenceRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingTemplateAttachmentRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingTemplateDefaultRepository;
import com.sellspark.SellsHRMS.service.greetings.GreetingSmtpSender.SmtpSendResult;

import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Controlled greeting delivery worker. Processes eligible persisted deliveries
 * using atomic claim leases, tenant SMTP only, bounded retries, and UNKNOWN
 * quarantine for ambiguous outcomes.
 * <p>
 * Sending is disabled by default via {@link GreetingDeliveryProperties#isEnabled()}.
 * A disabled worker returns immediately without claiming any delivery.
 * <p>
 * Claim and completion are separate transactional steps around the SMTP send, so
 * no database transaction is held open during network calls.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GreetingDeliveryWorker {

    private final GreetingDeliveryProperties properties;
    private final GreetingDeliveryService deliveryService;
    private final GreetingDeliveryRepository deliveryRepository;
    private final GreetingOccurrenceRepository occurrenceRepository;
    private final EmployeeRepository employeeRepository;
    private final GreetingTemplateDefaultRepository templateDefaultRepository;
    private final GreetingTemplateAttachmentRepository attachmentRepository;
    private final GreetingTemplateRenderer templateRenderer;
    private final GreetingSmtpSender smtpSender;

    /**
     * Processes a bounded batch of eligible deliveries. Each claim and each
     * completion is its own transaction; the SMTP send happens between them with
     * no database transaction open.
     *
     * @return number of deliveries processed in this batch
     */
    public int processDeliveries() {
        if (!properties.isEnabled()) {
            return 0;
        }

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime dueAtUtc = LocalDateTime.now(ZoneOffset.UTC);

        // Quarantine expired leases before discovery so no abandoned PROCESSING row is sent twice.
        int recovered = deliveryService.recoverExpiredLeases(now);
        if (recovered > 0) {
            log.warn("Recovered {} expired greeting delivery leases into UNKNOWN", recovered);
        }

        List<GreetingDeliveryRef> eligible = deliveryRepository.findEligibleForClaimRefs(
                claimableStatuses(), sendableOccurrenceStatuses(), now, dueAtUtc,
                org.springframework.data.domain.PageRequest.of(0, properties.getBatchSize()))
                .stream()
                .map(row -> new GreetingDeliveryRef((Long) row[0], (Long) row[1]))
                .toList();

        int processed = 0;
        for (GreetingDeliveryRef ref : eligible) {
            try {
                if (processOne(ref.organisationId(), ref.deliveryId())) {
                    processed++;
                }
            } catch (Exception exception) {
                log.error("Failed to process greeting delivery {} for org {}", ref.deliveryId(),
                        ref.organisationId(), exception);
            }
        }
        if (processed > 0) {
            log.info("Processed {} greeting deliveries in this batch", processed);
        }
        return processed;
    }

    /**
     * Scheduled entry point. Disabled by default. Runs only when both the master
     * delivery setting and the scheduler setting are explicitly enabled.
     * <p>
     * Overlap is prevented per instance by fixed-delay scheduling. Across
     * multiple instances, the database claim predicate is the only lock: each
     * delivery can be claimed by exactly one worker, so no Redis or other
     * distributed lock is required.
     */
    @Scheduled(fixedDelayString = "${greetings.delivery.scheduler.fixed-delay-ms:60000}")
    public void scheduledProcess() {
        if (!properties.isEnabled() || !properties.getScheduler().isEnabled()) {
            return;
        }
        prepareDueOccurrences();
        processDeliveries();
    }

    private void prepareDueOccurrences() {
        List<GreetingOccurrence> dueOccurrences = occurrenceRepository
                .findDueForDelivery(sendableOccurrenceStatuses(), LocalDateTime.now(ZoneOffset.UTC));
        for (var occurrence : dueOccurrences) {
            try {
                deliveryService.prepareDeliveries(occurrence.getId());
            } catch (Exception exception) {
                log.error("Failed to prepare due greeting occurrence {}", occurrence.getId(), exception);
            }
        }
    }

    private boolean processOne(Long organisationId, Long deliveryId) {
        // Step 1: Atomic claim (own transaction, commits before SMTP)
        GreetingDeliveryService.GreetingDeliveryClaimData claim = deliveryService.claimForProcessing(
                organisationId, deliveryId, properties.getLease());
        if (claim == null) {
            return false; // already claimed or not eligible
        }

        String claimToken = claim.claimToken();
        Long employeeId = claim.employeeId();
        Integer attemptCount = claim.attemptCount();

        // Step 2: Revalidate current employee email outside any DB transaction
        Employee employee = employeeRepository.findWithGreetingDetailsByIdAndOrganisationId(employeeId, organisationId)
                .orElse(null);
        if (employee == null) {
            failPermanently(organisationId, deliveryId, claimToken, "RECIPIENT_NOT_AVAILABLE");
            return true;
        }
        String email = normalizeEmail(employee.getEmail());
        if (email == null || !isValidEmail(email)) {
            String code = email == null ? "MISSING_EMAIL" : "INVALID_EMAIL";
            completeDefinitelyNotSent(organisationId, deliveryId, claimToken, attemptCount, code);
            return true;
        }

        // Step 3: Render from saved template snapshot (never latest mutable template)
        String subject;
        String htmlBody;
        if (claim.templateMode() == GreetingTemplateMode.CUSTOM) {
            subject = claim.customSubjectSnapshot();
            htmlBody = claim.customHtmlSnapshot();
        } else {
            var template = templateDefaultRepository.findByIdAndOccasionKey(
                    claim.templateDefaultId(), claim.occasionKey()).orElse(null);
            if (template == null) {
                failPermanently(organisationId, deliveryId, claimToken, "TEMPLATE_DEFAULT_MISSING");
                return true;
            }
            if (!java.util.Objects.equals(template.getVersion(), claim.templateDefaultVersion())) {
                completeDefinitelyNotSent(organisationId, deliveryId, claimToken, attemptCount,
                        "TEMPLATE_VERSION_MISMATCH");
                return true;
            }
            subject = template.getSubject();
            htmlBody = template.getHtmlBody();
        }

        String employeeName = employeeName(employee);
        var rendered = renderForDelivery(claim, employee, organisationId, deliveryId, claimToken, subject, htmlBody);
        if (rendered == null) {
            return true;
        }
    

        // Step 4: Send via tenant SMTP only (no platform fallback)
        List<Long> attachmentAssetIds = claim.audience() == null
                ? List.of()
                : attachmentRepository.findAttachmentAssetIds(
                        organisationId, claim.occasionKey(), claim.audience());
        SmtpSendResult result = smtpSender.send(organisationId, email, employeeName,
                rendered.subject(), rendered.htmlBody(), attachmentAssetIds);

        // Step 5: Complete based on classified outcome (separate transaction)
        switch (result.outcome()) {
            case SENT -> {
                if (!deliveryService.complete(organisationId, deliveryId, claimToken,
                        GreetingDeliveryService.DeliveryOutcome.SENT, null)) {
                    log.warn("Greeting delivery {} was sent but its claim token no longer owns the row",
                            deliveryId);
                }
            }
            case DEFINITELY_NOT_SENT -> completeDefinitelyNotSent(
                    organisationId, deliveryId, claimToken, attemptCount, result.failureCode());
            case AMBIGUOUS -> {
                if (!deliveryService.complete(organisationId, deliveryId, claimToken,
                        GreetingDeliveryService.DeliveryOutcome.AMBIGUOUS, result.failureCode())) {
                    log.warn("Greeting delivery {} outcome was ambiguous but its claim token no longer owns the row",
                            deliveryId);
                }
            }
        }
        return true;
    }

    private GreetingTemplateRenderer.RenderedGreeting renderForDelivery(
            GreetingDeliveryService.GreetingDeliveryClaimData claim,
            Employee employee,
            Long organisationId,
            Long deliveryId,
            String claimToken,
            String subject,
            String htmlBody) {
        try {
            Employee subjectEmployee = claim.subjectEmployeeId() == null
                    ? employee
                    : employeeRepository
                            .findWithGreetingDetailsByIdAndOrganisationId(
                                    claim.subjectEmployeeId(), organisationId)
                            .orElse(null);
            if (subjectEmployee == null) {
                if (!deliveryService.complete(organisationId, deliveryId, claimToken,
                        GreetingDeliveryService.DeliveryOutcome.DEFINITELY_NOT_SENT,
                        "SUBJECT_NOT_AVAILABLE")) {
                    log.warn("Greeting delivery {} subject failure was not persisted because its claim token no longer owns the row",
                            deliveryId);
                }
                return null;
            }
            var rendered = templateRenderer.render(
                    subject,
                    htmlBody,
                    GreetingTemplateContext.forEmployeeWithAudience(
                            employee,
                            organisationId,
                            claim.organisationName(),
                            claim.organisationEmail(),
                            claim.organisationTimeZone(),
                            claim.occasionName(),
                            subjectEmployee,
                            employee,
                            null));
            if (templateRenderer.hasUnresolvedPlaceholders(rendered.subject(), rendered.htmlBody())) {
                throw new IllegalStateException("Rendered greeting still contains unresolved placeholders");
            }
            return rendered;
        } catch (RuntimeException exception) {
            log.error("Greeting delivery {} could not be rendered", deliveryId, exception);
            if (!deliveryService.complete(organisationId, deliveryId, claimToken,
                    GreetingDeliveryService.DeliveryOutcome.DEFINITELY_NOT_SENT, "TEMPLATE_RENDER_FAILED")) {
                log.warn("Greeting delivery {} render failure was not persisted because its claim token no longer owns the row",
                        deliveryId);
            }
            return null;
        }
    }

    private void completeDefinitelyNotSent(Long organisationId, Long deliveryId, String claimToken,
            Integer attemptCount, String failureCode) {
        if (attemptCount == null) {
            attemptCount = 0;
        }
        if (attemptCount >= properties.getMaxAttempts()) {
            // Terminal failure: no retry, bounded by maxAttempts
            if (!deliveryService.complete(organisationId, deliveryId, claimToken,
                    GreetingDeliveryService.DeliveryOutcome.DEFINITELY_NOT_SENT, failureCode)) {
                log.warn("Greeting delivery {} failed terminally but its claim token no longer owns the row",
                        deliveryId);
            }
        } else {
            // Schedule bounded retry from the actual failure time
            LocalDateTime nextAttempt = LocalDateTime.now().plus(properties.getBackoff());
            if (!deliveryService.scheduleRetry(organisationId, deliveryId, claimToken, failureCode,
                    nextAttempt)) {
                log.warn("Greeting delivery {} retry was not scheduled because its claim token no longer owns the row",
                        deliveryId);
            }
        }
    }

    private static String normalizeEmail(String email) {
        if (email == null || email.isBlank()) {
            return null;
        }
        String trimmed = email.trim();
        int at = trimmed.lastIndexOf('@');
        if (at < 0) {
            return trimmed;
        }
        return trimmed.substring(0, at) + "@" + trimmed.substring(at + 1).toLowerCase();
    }

    private static boolean isValidEmail(String email) {
        if (email == null || email.length() > 254 || email.chars().anyMatch(Character::isWhitespace)
                || email.indexOf(',') >= 0) {
            return false;
        }
        try {
            InternetAddress address = new InternetAddress(email, true);
            address.validate();
            return email.equals(address.getAddress());
        } catch (AddressException exception) {
            return false;
        }
    }

    private static String employeeName(Employee employee) {
        String firstName = employee.getFirstName() == null ? "" : employee.getFirstName().trim();
        String lastName = employee.getLastName() == null ? "" : employee.getLastName().trim();
        String name = (firstName + " " + lastName).trim();
        return name.isEmpty() ? employee.getEmployeeCode() : name;
    }

    private java.util.Set<GreetingDeliveryStatus> claimableStatuses() {
        return java.util.EnumSet.of(GreetingDeliveryStatus.PENDING, GreetingDeliveryStatus.RETRYING);
    }

    private java.util.Set<GreetingOccurrenceStatus> sendableOccurrenceStatuses() {
        return java.util.EnumSet.of(GreetingOccurrenceStatus.PENDING, GreetingOccurrenceStatus.PROCESSING);
    }
    
     private void  failPermanently(Long organisationId, Long deliveryId, String claimToken, String failureCode) {
            if (!deliveryService.complete(organisationId, deliveryId, claimToken,
                    GreetingDeliveryService.DeliveryOutcome.DEFINITELY_NOT_SENT, failureCode)) {
                log.warn("Greeting delivery {} failure was not persisted because its claim token no longer owns the row",
                        deliveryId);
            }
    }

    /**
     * Lightweight reference to an eligible delivery, used for discovery without
     * loading full entity graphs.
     */
    public record GreetingDeliveryRef(Long organisationId, Long deliveryId) {
    }
}
