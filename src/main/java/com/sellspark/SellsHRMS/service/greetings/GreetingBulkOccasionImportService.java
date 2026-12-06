package com.sellspark.SellsHRMS.service.greetings;

import java.time.LocalDate;
import java.time.MonthDay;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.dto.greetings.GreetingBulkOccasionImportResponse;
import com.sellspark.SellsHRMS.dto.greetings.GreetingBulkOccasionRow;
import com.sellspark.SellsHRMS.entity.User;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccasionCatalog;
import com.sellspark.SellsHRMS.entity.greetings.GreetingRecurrenceType;
import com.sellspark.SellsHRMS.repository.greetings.GreetingOccasionCatalogRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingOccasionRepository;

import lombok.RequiredArgsConstructor;

/**
 * Validates and imports occasions from CSV/XLSX/pasted rows. Preview never writes.
 * A duplicate (existing or repeated in the file) is reported as skipped, never overwritten.
 */
@Service
@RequiredArgsConstructor
public class GreetingBulkOccasionImportService {

    private static final Pattern OCCASION_KEY_PATTERN = Pattern.compile("[A-Z0-9][A-Z0-9_-]{1,63}");
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ISO_LOCAL_DATE;

    private final GreetingOrganisationContextService contextService;
    private final GreetingOccasionCatalogRepository catalogRepository;
    private final GreetingOccasionRepository occasionRepository;
    private final GreetingOccasionService occasionService;

    @Transactional(readOnly = true)
    public GreetingBulkOccasionImportResponse preview(UserPrincipal principal, List<String[]> rows) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        return validateRows(rows, context.organisation().getId());
    }

    @Transactional
    public GreetingBulkOccasionImportResponse confirm(UserPrincipal principal, List<String[]> rows) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        GreetingBulkOccasionImportResponse validation = validateRows(rows, context.organisation().getId());

        List<GreetingBulkOccasionRow> results = new ArrayList<>(validation.results());
        int created = 0;
        int failed = 0;
        for (int i = 0; i < results.size(); i++) {
            GreetingBulkOccasionRow row = results.get(i);
            if (!row.valid()) {
                continue;
            }
            try {
                createFromRow(context, rows.get(i), row.rowNumber());
                created++;
            } catch (Exception exception) {
                failed++;
                results.set(i, new GreetingBulkOccasionRow(
                        row.rowNumber(), row.occasionName(), row.occasionType(), row.dateSource(),
                        row.date(), row.recurrence(), row.enabled(), "INVALID",
                        exception.getMessage(), false));
            }
        }
        return new GreetingBulkOccasionImportResponse(
                results.size(), validation.validRows(), validation.invalidRows(),
                created, validation.skippedCount(), failed, List.copyOf(results), null);
    }

    private GreetingBulkOccasionImportResponse validateRows(List<String[]> rows, Long organisationId) {
        List<GreetingBulkOccasionRow> results = new ArrayList<>(rows.size());
        Set<String> seenKeys = new HashSet<>();
        int valid = 0;
        int invalid = 0;
        int skipped = 0;

        for (int i = 0; i < rows.size(); i++) {
            GreetingBulkOccasionRow result = validateRow(i + 1, rows.get(i), organisationId, seenKeys);
            results.add(result);
            switch (result.status()) {
                case "VALID" -> valid++;
                case "SKIPPED" -> skipped++;
                default -> invalid++;
            }
        }

        return new GreetingBulkOccasionImportResponse(
                rows.size(), valid, invalid, 0, skipped, 0, List.copyOf(results), null);
    }

    private GreetingBulkOccasionRow validateRow(int rowNumber, String[] row, Long organisationId,
            Set<String> seenKeys) {
        if (row == null || row.length < 6) {
            return error(rowNumber, row, "Row must have at least 6 columns: occasionName, occasionType, "
                    + "dateSource, date, recurrence, enabled");
        }

        String occasionName = trim(row[0]);
        String dateValue = trim(row[3]);
        String recurrence = trim(row[4]);
        String enabled = trim(row[5]);

        if (occasionName == null || occasionName.isBlank()) {
            return error(rowNumber, row, "Occasion name is required");
        }
        if (occasionName.length() > 120) {
            return error(rowNumber, row, "Occasion name must not exceed 120 characters");
        }

        GreetingRecurrenceType recurrenceType;
        try {
            recurrenceType = GreetingRecurrenceType.valueOf(recurrence.toUpperCase(Locale.ROOT));
        } catch (Exception exception) {
            return error(rowNumber, row, "Invalid recurrence: " + recurrence);
        }

        switch (recurrenceType) {
            case FIXED_DATE -> {
                if (dateValue == null || dateValue.isBlank()) {
                    return error(rowNumber, row, "Fixed-date occasions require a date");
                }
                try {
                    LocalDate.parse(dateValue, DATE_FORMATTER);
                } catch (Exception exception) {
                    return error(rowNumber, row, "Invalid date format (use YYYY-MM-DD): " + dateValue);
                }
            }
            case ANNUAL_DATE -> {
                if (dateValue == null || dateValue.isBlank()) {
                    return error(rowNumber, row, "Annual occasions require a date (MM-DD)");
                }
                try {
                    parseMonthDay(dateValue);
                } catch (Exception exception) {
                    return error(rowNumber, row, "Invalid annual date (use MM-DD): " + dateValue);
                }
            }
            case VARIABLE_ANNUAL_DATE -> {
                // Date is supplied each year by the operator.
            }
        }

        boolean enabledFlag;
        if ("yes".equalsIgnoreCase(enabled) || "true".equalsIgnoreCase(enabled) || "1".equals(enabled)) {
            enabledFlag = true;
        } else if ("no".equalsIgnoreCase(enabled) || "false".equalsIgnoreCase(enabled) || "0".equals(enabled)
                || enabled.isBlank()) {
            enabledFlag = false;
        } else {
            return error(rowNumber, row, "Invalid enabled value (use Yes/No)");
        }

        String occasionKey = occasionKey(occasionName, rowNumber);
        if (occasionRepository.existsByOrganisation_IdAndOccasionKey(organisationId, occasionKey)
                || !seenKeys.add(occasionKey)) {
            return skipped(rowNumber, row, enabledFlag,
                    "Duplicate occasion skipped: " + occasionKey);
        }

        return new GreetingBulkOccasionRow(rowNumber, occasionName, trim(row[1]), trim(row[2]), dateValue,
                recurrence, String.valueOf(enabledFlag), "VALID", null, true);
    }

    private void createFromRow(GreetingAdministratorContext context, String[] row, int rowNumber) {
        String occasionName = trim(row[0]);
        String dateValue = trim(row[3]);
        String recurrence = trim(row[4]);
        String enabled = trim(row[5]);

        GreetingRecurrenceType recurrenceType = GreetingRecurrenceType.valueOf(recurrence.toUpperCase(Locale.ROOT));
        LocalDate fixedDate = null;
        Integer annualMonth = null;
        Integer annualDay = null;
        switch (recurrenceType) {
            case FIXED_DATE -> fixedDate = LocalDate.parse(dateValue, DATE_FORMATTER);
            case ANNUAL_DATE -> {
                MonthDay md = parseMonthDay(dateValue);
                annualMonth = md.getMonthValue();
                annualDay = md.getDayOfMonth();
            }
            case VARIABLE_ANNUAL_DATE -> {
            }
        }

        boolean enabledFlag = "yes".equalsIgnoreCase(enabled) || "true".equalsIgnoreCase(enabled)
                || "1".equals(enabled);
        String occasionKey = occasionKey(occasionName, rowNumber);
        GreetingOccasionCatalog catalog = catalogRepository.findByOccasionKey(occasionKey).orElse(null);

        String timezone = context.organisation().getTimeZone();
        if (timezone == null || timezone.isBlank()) {
            timezone = "UTC";
        }

        User user = context.user();
        UserPrincipal principal = UserPrincipal.builder()
                .id(user.getId())
                .email(user.getEmail())
                .organisationId(context.organisation().getId())
                .systemRole(user.getSystemRole() == null ? null : user.getSystemRole().name())
                .name(user.getEmail())
                .active(Boolean.TRUE.equals(user.getIsActive()))
                .authorities(List.of())
                .build();

        CreateGreetingOccasionCommand command = new CreateGreetingOccasionCommand(
                catalog == null ? null : catalog.getId(),
                catalog == null ? occasionKey : null,
                catalog == null ? occasionName : null,
                null,
                recurrenceType, fixedDate, annualMonth, annualDay, timezone);

        var occasion = occasionService.create(principal, command);
        if (enabledFlag) {
            try {
                occasionService.setEnabled(principal, occasion.getId(), true);
            } catch (IllegalStateException inactiveSmtp) {
                // Imported occasion stays disabled until tenant SMTP is configured.
            }
        }
    }

    private static MonthDay parseMonthDay(String value) {
        return MonthDay.parse(value.startsWith("--") ? value : "--" + value);
    }

    private static String occasionKey(String occasionName, int rowNumber) {
        String key = occasionName.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9_-]", "_");
        if (!OCCASION_KEY_PATTERN.matcher(key).matches()) {
            key = "OCC_" + rowNumber;
        }
        return key;
    }

    private static GreetingBulkOccasionRow error(int rowNumber, String[] row, String message) {
        return new GreetingBulkOccasionRow(rowNumber, field(row, 0), field(row, 1), field(row, 2),
                field(row, 3), field(row, 4), field(row, 5), "INVALID", message, false);
    }

    private static GreetingBulkOccasionRow skipped(int rowNumber, String[] row, boolean enabled, String message) {
        return new GreetingBulkOccasionRow(rowNumber, field(row, 0), field(row, 1), field(row, 2),
                field(row, 3), field(row, 4), String.valueOf(enabled), "SKIPPED", message, false);
    }

    private static String field(String[] row, int index) {
        return row != null && row.length > index ? trim(row[index]) : "";
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }
}
