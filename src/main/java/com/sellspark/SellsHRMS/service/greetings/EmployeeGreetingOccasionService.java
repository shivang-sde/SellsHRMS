package com.sellspark.SellsHRMS.service.greetings;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.MonthDay;
import java.time.Year;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Comparator;
import java.util.Locale;
import java.util.Set;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.greetings.EmployeeGreetingConfig;
import com.sellspark.SellsHRMS.entity.greetings.EmployeeGreetingDateAccuracy;
import com.sellspark.SellsHRMS.entity.greetings.EmployeeGreetingVerificationStatus;
import com.sellspark.SellsHRMS.entity.greetings.GreetingDeliveryStatus;
import com.sellspark.SellsHRMS.entity.greetings.GreetingLeapDayPolicy;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccasion;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccurrence;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccurrenceStatus;
import com.sellspark.SellsHRMS.repository.EmployeeRepository;
import com.sellspark.SellsHRMS.repository.greetings.EmployeeGreetingConfigRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingDeliveryRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingOccasionRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingOccurrenceRepository;

import lombok.RequiredArgsConstructor;

/**
 * Employee-based occasions (birthday and work anniversary) built on the existing
 * occasion -> occurrence -> delivery pipeline.
 * <p>
 * Effective date precedence: active celebration override, then the current
 * employee source date. A missing effective date produces no occurrence and is
 * reported to the administrator.
 */
@Service
@RequiredArgsConstructor
public class EmployeeGreetingOccasionService {

    public static final String BIRTHDAY_KEY = "EMPLOYEE_BIRTHDAY";
    public static final String ANNIVERSARY_KEY = "WORK_ANNIVERSARY";
    public static final List<String> OCCASION_KEYS = List.of(BIRTHDAY_KEY, ANNIVERSARY_KEY);

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final int MAX_REASON_LENGTH = 500;

    private final EmployeeRepository employeeRepository;
    private final GreetingOccasionRepository occasionRepository;
    private final GreetingOccurrenceRepository occurrenceRepository;
    private final GreetingDeliveryRepository deliveryRepository;
    private final EmployeeGreetingConfigRepository configRepository;
    private final GreetingOrganisationContextService contextService;
    private final EmployeeGreetingOccasionProperties properties;

    /* ========================================================================
       Configuration and automatic synchronisation
       ======================================================================== */

    @Transactional
    public ConfigurationResult configureAll(UserPrincipal principal) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        Long organisationId = context.organisation().getId();
        List<Employee> employees = employeeRepository.findByOrganisationIdAndDeletedFalseAndStatus(
                organisationId, Employee.EmployeeStatus.ACTIVE);

        int created = 0;
        int existing = 0;
        int missingSource = 0;
        int occasionMissing = 0;
        int occasionDisabled = 0;
        ReconcileCounts schedules = new ReconcileCounts();

        for (String occasionKey : OCCASION_KEYS) {
            GreetingOccasion occasion = occasionRepository
                    .findByOrganisation_IdAndOccasionKey(organisationId, occasionKey)
                    .orElse(null);
            if (occasion == null) {
                occasionMissing++;
                continue;
            }
            if (!Boolean.TRUE.equals(occasion.getEnabled())) {
                occasionDisabled++;
            }
            for (Employee employee : employees) {
                EmployeeGreetingConfig config = findConfig(organisationId, employee.getId(), occasionKey);
                if (config == null) {
                    config = createConfig(employee, occasionKey);
                    created++;
                } else {
                    existing++;
                }
                if (resolveEffectiveSource(employee, occasionKey, config) == null) {
                    missingSource++;
                }
                schedules.add(reconcile(employee, occasion, config));
            }
        }

        return new ConfigurationResult(employees.size(), created, existing, schedules.created,
                schedules.updated, schedules.cancelled, missingSource, occasionMissing, occasionDisabled);
    }

    /**
     * Ensures both employee occasions are configured for one employee and
     * reconciles future occurrences. Called on employee create/update/status
     * changes and by the scheduled maintenance sweep.
     */
    @Transactional
    public void syncEmployee(Long employeeId) {
        if (employeeId == null) {
            return;
        }
        Employee employee = employeeRepository.findById(employeeId).orElse(null);
        if (employee == null || employee.isDeleted()) {
            return;
        }
        Long organisationId = employee.getOrganisation().getId();
        for (String occasionKey : OCCASION_KEYS) {
            GreetingOccasion occasion = occasionRepository
                    .findByOrganisation_IdAndOccasionKey(organisationId, occasionKey)
                    .orElse(null);
            if (occasion == null) {
                continue;
            }
            EmployeeGreetingConfig config = findConfig(organisationId, employee.getId(), occasionKey);
            if (config == null) {
                config = createConfig(employee, occasionKey);
            }
            reconcile(employee, occasion, config);
        }
    }

    /**
     * Reconciles every configured employee for one occasion. Used after an
     * occasion is updated or enabled so date/time changes reach future
     * occurrences.
     */
    @Transactional
    public void syncOccasion(Long organisationId, String occasionKey) {
        if (organisationId == null || !OCCASION_KEYS.contains(occasionKey)) {
            return;
        }
        GreetingOccasion occasion = occasionRepository
                .findByOrganisation_IdAndOccasionKey(organisationId, occasionKey)
                .orElse(null);
        if (occasion == null) {
            return;
        }
        for (EmployeeGreetingConfig config : configRepository
                .findAllByOrganisation_IdAndOccasionKey(organisationId, occasionKey)) {
            reconcile(config.getEmployee(), occasion, config);
        }
    }

    /* ========================================================================
       Administration review
       ======================================================================== */

    @Transactional(readOnly = true)
    public List<ReviewRow> list(UserPrincipal principal, String occasionKeyFilter, String issueFilter,
            String verificationFilter) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        Long organisationId = context.organisation().getId();
        List<Employee> employees = employeeRepository.findByOrganisationIdAndDeletedFalseOrderByIdDesc(
                organisationId);
        String normalizedOccasion = normalizeOccasionKeyFilter(occasionKeyFilter);
        EmployeeGreetingVerificationStatus normalizedVerification = parseVerificationOrNull(verificationFilter);
        String normalizedIssue = blankToNull(issueFilter);

        List<ReviewRow> rows = new ArrayList<>();
        for (Employee employee : employees) {
            for (String occasionKey : OCCASION_KEYS) {
                if (normalizedOccasion != null && !normalizedOccasion.equals(occasionKey)) {
                    continue;
                }
                GreetingOccasion occasion = occasionRepository
                        .findByOrganisation_IdAndOccasionKey(organisationId, occasionKey)
                        .orElse(null);
                EmployeeGreetingConfig config = findConfig(organisationId, employee.getId(), occasionKey);
                ReviewRow row = toReviewRow(employee, occasion, config);
                if (normalizedVerification != null && row.verificationStatus() != normalizedVerification) {
                    continue;
                }
                if (normalizedIssue != null && !normalizedIssue.equals(row.issue())) {
                    continue;
                }
                rows.add(row);
            }
        }
        rows.sort(
    Comparator.comparing(
            ReviewRow::employeeName,
            Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)
        )
        .thenComparing(
            ReviewRow::occasionKey,
            Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)
        )
);
        return List.copyOf(rows);
    }

    @Transactional
    public ReviewRow updateConfig(UserPrincipal principal, Long employeeId, String occasionKey,
            String dateAccuracy, String verificationStatus, Boolean enabled) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        Long organisationId = context.organisation().getId();
        Employee employee = requireEmployee(organisationId, employeeId);
        String key = requireOccasionKey(occasionKey);
        GreetingOccasion occasion = requireOccasion(organisationId, key);
        EmployeeGreetingConfig config = requireConfig(employee, key);

        if (enabled != null) {
            config.setEnabled(enabled);
        }
        if (dateAccuracy != null && !dateAccuracy.isBlank()) {
            EmployeeGreetingDateAccuracy accuracy = parseAccuracy(dateAccuracy);
            config.setDateAccuracy(accuracy);
            if (accuracy == EmployeeGreetingDateAccuracy.DAY_MONTH_ONLY
                    && config.getVerificationStatus() == EmployeeGreetingVerificationStatus.VERIFIED) {
                config.setVerificationStatus(EmployeeGreetingVerificationStatus.DAY_MONTH_CONFIRMED);
            } else if (accuracy == EmployeeGreetingDateAccuracy.FULL_DATE
                    && config.getVerificationStatus() == EmployeeGreetingVerificationStatus.DAY_MONTH_CONFIRMED) {
                // A full date is no longer day-and-month-only; it must be verified again.
                config.setVerificationStatus(EmployeeGreetingVerificationStatus.UNVERIFIED);
            }
        }
        if (verificationStatus != null && !verificationStatus.isBlank()) {
            EmployeeGreetingVerificationStatus status = parseVerification(verificationStatus);
            if (status == EmployeeGreetingVerificationStatus.VERIFIED
                    && config.getDateAccuracy() == EmployeeGreetingDateAccuracy.DAY_MONTH_ONLY) {
                status = EmployeeGreetingVerificationStatus.DAY_MONTH_CONFIRMED;
            }
            if (status == EmployeeGreetingVerificationStatus.DAY_MONTH_CONFIRMED
                    && config.getDateAccuracy() != EmployeeGreetingDateAccuracy.DAY_MONTH_ONLY) {
                throw new IllegalArgumentException(
                        "Day and month confirmed requires day-and-month-only accuracy");
            }
            config.setVerificationStatus(status);
        }
        configRepository.save(config);
        reconcile(employee, occasion, config);
        return toReviewRow(employee, occasion, config);
    }

    @Transactional
    public ReviewRow updateOfficialDate(UserPrincipal principal, Long employeeId, String occasionKey,
            LocalDate date) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        Long organisationId = context.organisation().getId();
        Employee employee = requireEmployee(organisationId, employeeId);
        String key = requireOccasionKey(occasionKey);
        GreetingOccasion occasion = requireOccasion(organisationId, key);
        if (date == null) {
            throw new IllegalArgumentException("Official employee date is required");
        }
        if (date.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("Official employee dates cannot be in the future");
        }
        if (BIRTHDAY_KEY.equals(key)) {
            employee.setDob(date);
        } else {
            employee.setDateOfJoining(date);
        }
        employeeRepository.save(employee);
        EmployeeGreetingConfig config = requireConfig(employee, key);
        reconcile(employee, occasion, config);
        return toReviewRow(employee, occasion, config);
    }

    @Transactional
    public ReviewRow setOverride(UserPrincipal principal, Long employeeId, String occasionKey,
            LocalDate date, String reason) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        Long organisationId = context.organisation().getId();
        Employee employee = requireEmployee(organisationId, employeeId);
        String key = requireOccasionKey(occasionKey);
        GreetingOccasion occasion = requireOccasion(organisationId, key);
        if (date == null) {
            throw new IllegalArgumentException("Celebration date is required");
        }
        String normalizedReason = normalizeReason(reason);
        EmployeeGreetingConfig config = requireConfig(employee, key);
        config.setOverrideDate(date);
        config.setOverrideReason(normalizedReason);
        config.setOverrideBy(context.user().getId());
        config.setOverrideAt(LocalDateTime.now());
        configRepository.save(config);
        reconcile(employee, occasion, config);
        return toReviewRow(employee, occasion, config);
    }

    @Transactional
    public ReviewRow removeOverride(UserPrincipal principal, Long employeeId, String occasionKey) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        Long organisationId = context.organisation().getId();
        Employee employee = requireEmployee(organisationId, employeeId);
        String key = requireOccasionKey(occasionKey);
        GreetingOccasion occasion = requireOccasion(organisationId, key);
        EmployeeGreetingConfig config = requireConfig(employee, key);
        config.setOverrideDate(null);
        config.setOverrideReason(null);
        config.setOverrideBy(null);
        config.setOverrideAt(null);
        configRepository.save(config);
        reconcile(employee, occasion, config);
        return toReviewRow(employee, occasion, config);
    }

    @Transactional
    public int reconcileAll(UserPrincipal principal) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        int reconciled = 0;
        for (EmployeeGreetingConfig config : configRepository.findAllByOrganisation_Id(
                context.organisation().getId())) {
            Employee employee = config.getEmployee();
            if (employee == null || employee.isDeleted()) {
                continue;
            }
            GreetingOccasion occasion = occasionRepository
                    .findByOrganisation_IdAndOccasionKey(employee.getOrganisation().getId(),
                            config.getOccasionKey())
                    .orElse(null);
            if (occasion == null) {
                continue;
            }
            reconcile(employee, occasion, config);
            reconciled++;
        }
        return reconciled;
    }

    /* ========================================================================
       Bulk correction
       ======================================================================== */

    @Transactional(readOnly = true)
    public BulkResult previewBulk(UserPrincipal principal, List<String[]> rows) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        return validateBulk(context, rows);
    }

    @Transactional
    public BulkResult confirmBulk(UserPrincipal principal, List<String[]> rows) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        BulkResult validation = validateBulk(context, rows);
        List<BulkRow> results = new ArrayList<>(validation.rows());
        int applied = 0;
        int failed = 0;
        for (int i = 0; i < results.size(); i++) {
            BulkRow row = results.get(i);
            if (!"VALID".equals(row.status())) {
                continue;
            }
            try {
                applyBulkRow(context, row);
                applied++;
            } catch (RuntimeException exception) {
                failed++;
                results.set(i, row.failed("Could not apply: " + exception.getMessage()));
            }
        }
        return new BulkResult(results.size(), validation.validRows(), validation.rejectedRows(), applied,
                failed, List.copyOf(results));
    }

    private BulkResult validateBulk(GreetingAdministratorContext context, List<String[]> rows) {
        Long organisationId = context.organisation().getId();
        List<BulkRow> results = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        int valid = 0;
        int rejected = 0;

        for (int i = 0; i < rows.size(); i++) {
            BulkRow row = validateBulkRow(i + 1, rows.get(i), organisationId, seen);
            results.add(row);
            if ("VALID".equals(row.status())) {
                valid++;
            } else {
                rejected++;
            }
        }
        return new BulkResult(results.size(), valid, rejected, 0, 0, List.copyOf(results));
    }

    private BulkRow validateBulkRow(int rowNumber, String[] row, Long organisationId, Set<String> seen) {
        if (row == null || row.length < 3) {
            return BulkRow.rejected(rowNumber, field(row, 0), null, null, null, null,
                    "Row must contain employeeCode, occasionKey and date");
        }
        String employeeCode = field(row, 0);
        String occasionKeyRaw = field(row, 1);
        String dateValue = field(row, 2);
        String applyToRaw = field(row, 3);
        String accuracyRaw = field(row, 4);
        String verificationRaw = field(row, 5);
        String reason = field(row, 6);

        if (employeeCode.isBlank()) {
            return BulkRow.rejected(rowNumber, employeeCode, null, occasionKeyRaw, dateValue, null,
                    "Employee code is required");
        }
        String occasionKey;
        try {
            occasionKey = requireOccasionKey(occasionKeyRaw);
        } catch (IllegalArgumentException exception) {
            return BulkRow.rejected(rowNumber, employeeCode, null, occasionKeyRaw, dateValue, null,
                    exception.getMessage());
        }
        Employee employee = employeeRepository
                .findByOrganisationIdAndEmployeeCode(organisationId, employeeCode)
                .orElse(null);
        if (employee == null || employee.isDeleted()) {
            return BulkRow.rejected(rowNumber, employeeCode, null, occasionKey, dateValue, null,
                    "Employee code was not found in this organisation");
        }
        LocalDate date;
        try {
            date = LocalDate.parse(dateValue, DATE_FORMAT);
        } catch (DateTimeParseException exception) {
            return BulkRow.rejected(rowNumber, employeeCode, employee.getFullName(), occasionKey, dateValue,
                    null, "Invalid date (use YYYY-MM-DD): " + dateValue);
        }

        BulkApplyTo applyTo;
        try {
            applyTo = parseApplyTo(applyToRaw);
        } catch (IllegalArgumentException exception) {
            return BulkRow.rejected(rowNumber, employeeCode, employee.getFullName(), occasionKey,
                    dateValue, null, exception.getMessage());
        }
        EmployeeGreetingDateAccuracy accuracy = null;
        if (!accuracyRaw.isBlank()) {
            try {
                accuracy = parseAccuracy(accuracyRaw);
            } catch (IllegalArgumentException exception) {
                return BulkRow.rejected(rowNumber, employeeCode, employee.getFullName(), occasionKey,
                        dateValue, null, exception.getMessage());
            }
        }
        EmployeeGreetingVerificationStatus verification = null;
        if (!verificationRaw.isBlank()) {
            try {
                verification = parseVerification(verificationRaw);
            } catch (IllegalArgumentException exception) {
                return BulkRow.rejected(rowNumber, employeeCode, employee.getFullName(), occasionKey,
                        dateValue, null, exception.getMessage());
            }
        }
        if (applyTo == BulkApplyTo.CELEBRATION && reason.isBlank()) {
            return BulkRow.rejected(rowNumber, employeeCode, employee.getFullName(), occasionKey,
                    dateValue, applyTo, "A reason is required when applying a celebration-date override");
        }
        if (applyTo == BulkApplyTo.OFFICIAL && date.isAfter(LocalDate.now())) {
            return BulkRow.rejected(rowNumber, employeeCode, employee.getFullName(), occasionKey,
                    dateValue, applyTo, "Official dates cannot be in the future");
        }
        if (!seen.add(employeeCode + "|" + occasionKey)) {
            return BulkRow.rejected(rowNumber, employeeCode, employee.getFullName(), occasionKey,
                    dateValue, applyTo, "Duplicate employee and occasion in this file");
        }

        EmployeeGreetingConfig config = findConfig(organisationId, employee.getId(), occasionKey);
        LocalDate currentDate = applyTo == BulkApplyTo.CELEBRATION
                ? (config == null ? null : config.getOverrideDate())
                : officialDate(employee, occasionKey);
        return new BulkRow(rowNumber, employeeCode, employee.getFullName(), occasionKey, applyTo,
                currentDate, date, accuracy, verification, reason, "VALID", null);
    }

    private void applyBulkRow(GreetingAdministratorContext context, BulkRow row) {
        Long organisationId = context.organisation().getId();
        Employee employee = requireEmployee(organisationId,
                employeeRepository.findByOrganisationIdAndEmployeeCode(organisationId, row.employeeCode())
                        .map(Employee::getId)
                        .orElseThrow(() -> new IllegalArgumentException("Employee not found")));
        GreetingOccasion occasion = requireOccasion(organisationId, row.occasionKey());

        if (row.applyTo() == BulkApplyTo.OFFICIAL) {
            if (BIRTHDAY_KEY.equals(row.occasionKey())) {
                employee.setDob(row.newDate());
            } else {
                employee.setDateOfJoining(row.newDate());
            }
            employeeRepository.save(employee);
        }

        EmployeeGreetingConfig config = requireConfig(employee, row.occasionKey());
        if (row.accuracy() != null) {
            config.setDateAccuracy(row.accuracy());
        }
        if (row.verificationStatus() != null) {
            if (row.verificationStatus() == EmployeeGreetingVerificationStatus.DAY_MONTH_CONFIRMED
                    && config.getDateAccuracy() != EmployeeGreetingDateAccuracy.DAY_MONTH_ONLY) {
                throw new IllegalArgumentException(
                        "Day and month confirmed requires day-and-month-only accuracy");
            }
            config.setVerificationStatus(row.verificationStatus());
        }
        if (row.applyTo() == BulkApplyTo.CELEBRATION) {
            config.setOverrideDate(row.newDate());
            config.setOverrideReason(row.reason());
            config.setOverrideBy(context.user().getId());
            config.setOverrideAt(LocalDateTime.now());
        }
        configRepository.save(config);
        reconcile(employee, occasion, config);
    }

    /* ========================================================================
       Reconciliation
       ======================================================================== */

    private ReconcileCounts reconcile(Employee employee, GreetingOccasion occasion,
            EmployeeGreetingConfig config) {
        ReconcileCounts counts = new ReconcileCounts();
        Long organisationId = employee.getOrganisation().getId();
        LocalDate source = resolveEffectiveSource(employee, config.getOccasionKey(), config);
        boolean schedulable = Boolean.TRUE.equals(config.getEnabled())
                && Boolean.TRUE.equals(occasion.getEnabled())
                && !employee.isDeleted()
                && employee.getStatus() == Employee.EmployeeStatus.ACTIVE
                && source != null;

        if (!schedulable) {
            counts.cancelled += cancelFutureOccurrences(organisationId, occasion.getId(), employee.getId());
            return counts;
        }

        ZoneId zone = resolveZone(occasion, employee.getOrganisation());
        LocalDate today = LocalDate.now(zone);
        int startYear = today.getYear();
        LocalDate sourceDate = source;
        EmployeeGreetingDateAccuracy accuracy = BIRTHDAY_KEY.equals(config.getOccasionKey())
                && config.getDateAccuracy() == EmployeeGreetingDateAccuracy.DAY_MONTH_ONLY
                        ? EmployeeGreetingDateAccuracy.DAY_MONTH_ONLY
                        : EmployeeGreetingDateAccuracy.FULL_DATE;

        for (int year = startYear; year <= startYear + 1; year++) {
            LocalDate occurrenceDate = resolveOccurrenceDate(sourceDate, accuracy, year,
                    properties.getLeapDayPolicy());
            GreetingOccurrence occurrence = occurrenceRepository
                    .findByOrganisation_IdAndOccasion_IdAndOccurrenceYearAndSubjectEmployeeId(
                            organisationId, occasion.getId(), year, employee.getId())
                    .orElse(null);

            if (occurrenceDate == null || (year == startYear && occurrenceDate.isBefore(today))) {
                // The effective date has gone (or the leap-day policy skips this year).
                // Cancel a still-pending occurrence so a stale greeting is never sent late.
                if (occurrence != null && occurrence.getStatus() == GreetingOccurrenceStatus.PENDING
                        && canReschedule(organisationId, occurrence)) {
                    occurrence.setStatus(GreetingOccurrenceStatus.CANCELLED);
                    occurrenceRepository.save(occurrence);
                    counts.cancelled++;
                }
                continue;
            }
            LocalDateTime scheduledLocal = occurrenceDate.atTime(properties.getSendTime());
            LocalDateTime scheduledUtc = toUtc(scheduledLocal, zone);

            if (occurrence == null) {
                occurrence = GreetingOccurrence.builder()
                        .organisation(employee.getOrganisation())
                        .occasion(occasion)
                        .subjectEmployeeId(employee.getId())
                        .occurrenceYear(year)
                        .scheduledLocalDateTime(scheduledLocal)
                        .timezone(zone.getId())
                        .scheduledAtUtc(scheduledUtc)
                        .build();
                try {
                    occurrenceRepository.saveAndFlush(occurrence);
                    counts.created++;
                } catch (DataIntegrityViolationException exception) {
                    // Another synchronisation created it first; leave that row untouched.
                }
                continue;
            }

            boolean sameSchedule = occurrence.getScheduledLocalDateTime().equals(scheduledLocal)
                    && occurrence.getTimezone().equals(zone.getId());
            boolean revive = occurrence.getStatus() == GreetingOccurrenceStatus.CANCELLED;
            if (sameSchedule && !revive) {
                continue;
            }
            if (!canReschedule(organisationId, occurrence)) {
                counts.protectedOccurrences++;
                continue;
            }
            occurrence.setScheduledLocalDateTime(scheduledLocal);
            occurrence.setTimezone(zone.getId());
            occurrence.setScheduledAtUtc(scheduledUtc);
            if (revive) {
                // The employee or date became eligible again before the send time:
                // revive the unsent occurrence instead of leaving it cancelled.
                occurrence.setStatus(GreetingOccurrenceStatus.PENDING);
            }
            occurrenceRepository.save(occurrence);
            counts.updated++;
        }
        return counts;
    }

    private int cancelFutureOccurrences(Long organisationId, Long occasionId, Long employeeId) {
        int cancelled = 0;
        int currentYear = LocalDate.now().getYear();
        for (GreetingOccurrence occurrence : occurrenceRepository
                .findAllByOrganisation_IdAndOccasion_IdAndSubjectEmployeeIdAndOccurrenceYearGreaterThanEqualOrderByOccurrenceYearAsc(
                        organisationId, occasionId, employeeId, currentYear)) {
            if (occurrence.getStatus() != GreetingOccurrenceStatus.PENDING) {
                continue;
            }
            if (!canReschedule(organisationId, occurrence)) {
                continue;
            }
            occurrence.setStatus(GreetingOccurrenceStatus.CANCELLED);
            occurrenceRepository.save(occurrence);
            cancelled++;
        }
        return cancelled;
    }

    private boolean canReschedule(Long organisationId, GreetingOccurrence occurrence) {
        if (occurrence.getStatus() != GreetingOccurrenceStatus.PENDING
                && occurrence.getStatus() != GreetingOccurrenceStatus.CANCELLED) {
            return false;
        }
        return deliveryRepository.findAllByOrganisation_IdAndOccurrence_Id(organisationId, occurrence.getId())
                .stream()
                .noneMatch(delivery -> delivery.getStatus() == GreetingDeliveryStatus.PROCESSING
                        || delivery.getStatus() == GreetingDeliveryStatus.SENT
                        || delivery.getStatus() == GreetingDeliveryStatus.RETRYING
                        || delivery.getStatus() == GreetingDeliveryStatus.UNKNOWN);
    }

    /* ========================================================================
       Date resolution
       ======================================================================== */

    /**
     * Resolves the annual celebration date for a source date. The year component
     * of the source is intentionally ignored; day/month-only birthdays must never
     * infer an age from a missing birth year.
     */
    public static LocalDate resolveOccurrenceDate(LocalDate source, EmployeeGreetingDateAccuracy accuracy,
            int occurrenceYear, GreetingLeapDayPolicy leapDayPolicy) {
        if (source == null) {
            return null;
        }
        MonthDay monthDay = MonthDay.from(source);
        if (monthDay.getMonthValue() == 2 && monthDay.getDayOfMonth() == 29
                && !Year.isLeap(occurrenceYear)) {
            GreetingLeapDayPolicy policy = leapDayPolicy == null
                    ? GreetingLeapDayPolicy.FEBRUARY_28
                    : leapDayPolicy;
            return switch (policy) {
                case FEBRUARY_28 -> LocalDate.of(occurrenceYear, 2, 28);
                case MARCH_01 -> LocalDate.of(occurrenceYear, 3, 1);
                case SKIP -> null;
            };
        }
        return LocalDate.of(occurrenceYear, monthDay.getMonthValue(), monthDay.getDayOfMonth());
    }

    static LocalDate resolveEffectiveSource(Employee employee, String occasionKey,
            EmployeeGreetingConfig config) {
        if (config != null && config.getOverrideDate() != null) {
            return config.getOverrideDate();
        }
        return officialDate(employee, occasionKey);
    }

    private static LocalDate officialDate(Employee employee, String occasionKey) {
        return BIRTHDAY_KEY.equals(occasionKey) ? employee.getDob() : employee.getDateOfJoining();
    }

    /* ========================================================================
       Review rows and helpers
       ======================================================================== */

    private ReviewRow toReviewRow(Employee employee, GreetingOccasion occasion,
            EmployeeGreetingConfig config) {
        String occasionKey = occasion == null ? null : occasion.getOccasionKey();
        LocalDate officialDate = occasionKey == null ? null : officialDate(employee, occasionKey);
        LocalDate overrideDate = config == null ? null : config.getOverrideDate();
        LocalDate effectiveDate = overrideDate != null ? overrideDate : officialDate;
        EmployeeGreetingDateAccuracy accuracy = config == null
                ? EmployeeGreetingDateAccuracy.FULL_DATE
                : config.getDateAccuracy();
        EmployeeGreetingVerificationStatus verification = config == null
                ? EmployeeGreetingVerificationStatus.UNVERIFIED
                : config.getVerificationStatus();
        GreetingOccurrence next = occasion == null || config == null
                ? null
                : nextOccurrence(employee, occasion);
        String issue = null;
        if (occasion == null) {
            issue = "OCCASION_NOT_CONFIGURED";
        } else if (config == null) {
            issue = "MISSING_CONFIGURATION";
        } else if (effectiveDate == null) {
            issue = BIRTHDAY_KEY.equals(occasionKey) ? "MISSING_DATE_OF_BIRTH" : "MISSING_JOINING_DATE";
        } else if (!Boolean.TRUE.equals(occasion.getEnabled())) {
            issue = "OCCASION_DISABLED";
        } else if (config.getVerificationStatus() == EmployeeGreetingVerificationStatus.NEEDS_CORRECTION) {
            issue = "NEEDS_CORRECTION";
        } else if (BIRTHDAY_KEY.equals(occasionKey) && overrideDate == null
                && config.getVerificationStatus() == EmployeeGreetingVerificationStatus.UNVERIFIED) {
            issue = "UNVERIFIED_DATE_OF_BIRTH";
        }

        return new ReviewRow(employee.getId(), employee.getEmployeeCode(), employeeName(employee),
                employee.getEmail(), occasionKey,
                occasion == null ? occasionKey : occasion.getOccasionName(),
                config != null, config == null || Boolean.TRUE.equals(config.getEnabled()),
                officialDate, effectiveDate, overrideDate,
                config == null ? null : config.getOverrideReason(),
                accuracy, verification,
                next == null ? null : next.getId(),
                next == null ? null : next.getScheduledLocalDateTime().toLocalDate(),
                next == null ? null : next.getStatus().name(),
                issue);
    }

    private GreetingOccurrence nextOccurrence(Employee employee, GreetingOccasion occasion) {
        return occurrenceRepository
                .findAllByOrganisation_IdAndOccasion_IdAndSubjectEmployeeIdAndOccurrenceYearGreaterThanEqualOrderByOccurrenceYearAsc(
                        employee.getOrganisation().getId(), occasion.getId(), employee.getId(),
                        LocalDate.now().getYear())
                .stream()
                .filter(occurrence -> occurrence.getStatus().allowsDeliveryActivity())
                .findFirst()
                .orElse(null);
    }

    private EmployeeGreetingConfig findConfig(Long organisationId, Long employeeId, String occasionKey) {
        return configRepository.findByOrganisation_IdAndEmployee_IdAndOccasionKey(
                organisationId, employeeId, occasionKey).orElse(null);
    }

    private EmployeeGreetingConfig requireConfig(Employee employee, String occasionKey) {
        Long organisationId = employee.getOrganisation().getId();
        EmployeeGreetingConfig config = findConfig(organisationId, employee.getId(), occasionKey);
        return config == null ? createConfig(employee, occasionKey) : config;
    }

    private EmployeeGreetingConfig createConfig(Employee employee, String occasionKey) {
        Long organisationId = employee.getOrganisation().getId();
        EmployeeGreetingConfig config = EmployeeGreetingConfig.builder()
                .organisation(employee.getOrganisation())
                .employee(employee)
                .occasionKey(occasionKey)
                .build();
        try {
            return configRepository.saveAndFlush(config);
        } catch (DataIntegrityViolationException exception) {
            return configRepository.findByOrganisation_IdAndEmployee_IdAndOccasionKey(
                    organisationId, employee.getId(), occasionKey)
                    .orElseThrow(() -> exception);
        }
    }

    private Employee requireEmployee(Long organisationId, Long employeeId) {
        Employee employee = employeeRepository.findByIdAndDeletedFalse(employeeId)
                .orElseThrow(() -> new IllegalArgumentException("Employee not found"));
        if (employee.getOrganisation() == null
                || !organisationId.equals(employee.getOrganisation().getId())) {
            throw new IllegalArgumentException("Employee not found for this organisation");
        }
        return employee;
    }

    private GreetingOccasion requireOccasion(Long organisationId, String occasionKey) {
        return occasionRepository.findByOrganisation_IdAndOccasionKey(organisationId, occasionKey)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Occasion " + occasionKey + " is not configured for this organisation"));
    }

    private static String normalizeOccasionKeyFilter(String value) {
        String normalized = blankToNull(value);
        if (normalized == null) {
            return null;
        }
        return normalized.toUpperCase(Locale.ROOT);
    }

    private static String requireOccasionKey(String value) {
        String normalized = value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
        if (!OCCASION_KEYS.contains(normalized)) {
            throw new IllegalArgumentException(
                    "Occasion must be EMPLOYEE_BIRTHDAY or WORK_ANNIVERSARY");
        }
        return normalized;
    }

    private static EmployeeGreetingDateAccuracy parseAccuracy(String value) {
        try {
            return EmployeeGreetingDateAccuracy.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException(
                    "Date accuracy must be FULL_DATE or DAY_MONTH_ONLY: " + value);
        }
    }

    private static EmployeeGreetingVerificationStatus parseVerification(String value) {
        try {
            return EmployeeGreetingVerificationStatus.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException(
                    "Verification status must be UNVERIFIED, VERIFIED, NEEDS_CORRECTION or DAY_MONTH_CONFIRMED: "
                            + value);
        }
    }

    private static EmployeeGreetingVerificationStatus parseVerificationOrNull(String value) {
        String normalized = blankToNull(value);
        return normalized == null ? null : parseVerification(normalized);
    }

    private static BulkApplyTo parseApplyTo(String value) {
        if (value == null || value.isBlank()) {
            return BulkApplyTo.OFFICIAL;
        }
        try {
            return BulkApplyTo.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException("Apply-to must be OFFICIAL or CELEBRATION: " + value);
        }
    }

    private static String normalizeReason(String reason) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("A reason is required for a celebration-date override");
        }
        String normalized = reason.trim();
        if (normalized.length() > MAX_REASON_LENGTH) {
            throw new IllegalArgumentException("Override reason must not exceed 500 characters");
        }
        return normalized;
    }

    private static ZoneId resolveZone(GreetingOccasion occasion, com.sellspark.SellsHRMS.entity.Organisation organisation) {
        String timezone = occasion.getTimezone();
        if (timezone == null || timezone.isBlank()) {
            timezone = organisation.getTimeZone();
        }
        if (timezone == null || timezone.isBlank()) {
            timezone = "UTC";
        }
        return ZoneId.of(timezone);
    }

    private static LocalDateTime toUtc(LocalDateTime local, ZoneId zone) {
        ZonedDateTime zoned = local.atZone(zone);
        return zoned.withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
    }

    private static String employeeName(Employee employee) {
        String name = employee.getFullName();
        return name == null || name.isBlank() ? employee.getEmployeeCode() : name;
    }

    private static String field(String[] row, int index) {
        return row != null && row.length > index && row[index] != null ? row[index].trim() : "";
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    /* ========================================================================
       Result records
       ======================================================================== */

    public record ConfigurationResult(int employees, int configurationsCreated, int configurationsExisting,
            int schedulesCreated, int schedulesUpdated, int schedulesCancelled, int skippedMissingSourceDate,
            int skippedOccasionMissing, int skippedOccasionDisabled) {
    }

    public record ReviewRow(Long employeeId, String employeeCode, String employeeName, String email,
            String occasionKey, String occasionName, boolean configured, boolean enabled,
            LocalDate officialDate, LocalDate effectiveDate, LocalDate overrideDate, String overrideReason,
            EmployeeGreetingDateAccuracy dateAccuracy,
            EmployeeGreetingVerificationStatus verificationStatus,
            Long nextOccurrenceId, LocalDate nextOccurrenceDate, String nextOccurrenceStatus,
            String issue) {
    }

    public record BulkResult(int totalRows, int validRows, int rejectedRows, int appliedRows, int failedRows,
            List<BulkRow> rows) {
    }

    public record BulkRow(int rowNumber, String employeeCode, String employeeName, String occasionKey,
            BulkApplyTo applyTo, LocalDate currentDate, LocalDate newDate,
            EmployeeGreetingDateAccuracy accuracy,
            EmployeeGreetingVerificationStatus verificationStatus, String reason, String status,
            String message) {

        static BulkRow rejected(int rowNumber, String employeeCode, String employeeName, String occasionKey,
                String dateValue, BulkApplyTo applyTo, String message) {
            LocalDate proposedDate = null;
            if (dateValue != null && !dateValue.isBlank()) {
                try {
                    proposedDate = LocalDate.parse(dateValue, DATE_FORMAT);
                } catch (DateTimeParseException ignored) {
                    // Keep the date empty; the message explains why.
                }
            }
            return new BulkRow(rowNumber, employeeCode, employeeName,
                    occasionKey == null ? null : occasionKey.toUpperCase(Locale.ROOT),
                    applyTo, null, proposedDate, null, null, null, "REJECTED", message);
        }

        BulkRow failed(String message) {
            return new BulkRow(rowNumber, employeeCode, employeeName, occasionKey, applyTo, currentDate,
                    newDate, accuracy, verificationStatus, reason, "FAILED", message);
        }
    }

    public enum BulkApplyTo {
        OFFICIAL,
        CELEBRATION
    }

    private static final class ReconcileCounts {
        int created;
        int updated;
        int cancelled;
        int protectedOccurrences;

        void add(ReconcileCounts other) {
            created += other.created;
            updated += other.updated;
            cancelled += other.cancelled;
            protectedOccurrences += other.protectedOccurrences;
        }
    }
}
