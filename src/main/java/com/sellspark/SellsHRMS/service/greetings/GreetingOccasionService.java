package com.sellspark.SellsHRMS.service.greetings;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.MonthDay;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.exception.greetings.GreetingNotFoundException;
import com.sellspark.SellsHRMS.notification.entity.OrgEmailConfig;
import com.sellspark.SellsHRMS.notification.repository.OrganisationEmailConfigRepository;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccasion;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccasionCatalog;
import com.sellspark.SellsHRMS.entity.greetings.GreetingRecurrenceType;
import com.sellspark.SellsHRMS.repository.greetings.GreetingOccasionCatalogRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingOccasionRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class GreetingOccasionService {

    private static final Pattern OCCASION_KEY_PATTERN = Pattern.compile("[A-Z0-9][A-Z0-9_-]{1,63}");

    private final GreetingOrganisationContextService contextService;
    private final GreetingOccasionCatalogRepository catalogRepository;
    private final GreetingOccasionRepository occasionRepository;
    private final OrganisationEmailConfigRepository emailConfigRepository;
    private final EmployeeGreetingOccasionService employeeGreetingOccasionService;

    @Transactional(readOnly = true)
    public List<GreetingOccasionCatalog> getSystemOccasions(UserPrincipal principal) {
        contextService.requireAdministrator(principal);
        return catalogRepository.findAllByActiveTrueOrderByOccasionNameAsc();
    }

    @Transactional(readOnly = true)
    public boolean isSystemOccasionAdded(UserPrincipal principal, Long catalogId) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        return occasionRepository.existsByOrganisation_IdAndSystemCatalog_Id(
                context.organisation().getId(), catalogId);
    }

    @Transactional(readOnly = true)
    public List<GreetingOccasion> getOrganisationOccasions(UserPrincipal principal) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        return occasionRepository.findAllByOrganisation_IdOrderByOccasionNameAsc(context.organisation().getId());
    }

    @Transactional(readOnly = true)
    public boolean hasActiveSmtpConfiguration(UserPrincipal principal) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        return hasActiveSmtpConfiguration(context.organisation().getId());
    }

    @Transactional(readOnly = true)
    public GreetingOccasion get(UserPrincipal principal, Long occasionId) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        return occasionRepository.findByIdAndOrganisation_Id(occasionId, context.organisation().getId())
                .orElseThrow(() -> new GreetingNotFoundException("Greeting occasion not found"));
    }

    @Transactional
    public GreetingOccasion setEnabled(UserPrincipal principal, Long occasionId, Boolean enabled) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        if (enabled == null) {
            throw new IllegalArgumentException("Enabled state is required");
        }
        GreetingOccasion occasion = occasionRepository
                .findByIdAndOrganisation_Id(occasionId, context.organisation().getId())
                .orElseThrow(() -> new GreetingNotFoundException("Greeting occasion not found"));
        if (Boolean.TRUE.equals(enabled) && !Boolean.TRUE.equals(occasion.getEnabled())) {
            requireActiveSmtpConfiguration(context.organisation().getId());
        }
        occasion.setEnabled(enabled);
        occasion.setUpdatedBy(context.user());
        GreetingOccasion saved = occasionRepository.save(occasion);
        employeeGreetingOccasionService.syncOccasion(context.organisation().getId(), saved.getOccasionKey());
        return saved;
    }

    @Transactional
    public GreetingOccasion create(UserPrincipal principal, CreateGreetingOccasionCommand command) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        if (command == null) {
            throw new IllegalArgumentException("Occasion details are required");
        }

        GreetingOccasionCatalog catalog = command.systemCatalogId() == null
                ? null
                : catalogRepository.findByIdAndActiveTrue(command.systemCatalogId())
                        .orElseThrow(() -> new GreetingNotFoundException("System occasion not found"));
        if (catalog != null && occasionRepository.existsByOrganisation_IdAndSystemCatalog_Id(
                context.organisation().getId(), catalog.getId())) {
            throw new IllegalArgumentException("This system occasion has already been added");
        }

        String occasionKey = catalog == null
                ? normalizeKey(command.occasionKey())
                : catalog.getOccasionKey();
        if (catalog == null && catalogRepository.existsByOccasionKey(occasionKey)) {
            throw new IllegalArgumentException("System occasion keys must be selected from the system catalogue");
        }
        String occasionName = catalog == null
                ? requireText(command.occasionName(), "Occasion name is required")
                : catalog.getOccasionName();
        if (catalog == null && command.description() != null && command.description().length() > 500) {
            throw new IllegalArgumentException("Occasion description must not exceed 500 characters");
        }

        if (occasionRepository.existsByOrganisation_IdAndOccasionKey(context.organisation().getId(), occasionKey)) {
            throw new IllegalArgumentException("An occasion with this key already exists for the organisation");
        }

        GreetingRecurrenceType recurrenceType = command.recurrenceType() != null
                ? command.recurrenceType()
                : catalog == null ? null : catalog.getDefaultRecurrenceType();
        Integer annualMonth = command.annualMonth();
        Integer annualDay = command.annualDay();
        java.time.LocalDate fixedDate = command.fixedDate();
        if (catalog != null && recurrenceType == catalog.getDefaultRecurrenceType()) {
            if (fixedDate == null) {
                fixedDate = catalog.getDefaultFixedDate();
            }
            if (annualMonth == null) {
                annualMonth = catalog.getDefaultAnnualMonth();
            }
            if (annualDay == null) {
                annualDay = catalog.getDefaultAnnualDay();
            }
        }
        validateSchedule(recurrenceType, fixedDate, annualMonth, annualDay);

        String timezone = command.timezone();
        if (timezone == null || timezone.isBlank()) {
            timezone = context.organisation().getTimeZone();
        }
        if (timezone == null || timezone.isBlank()) {
            throw new IllegalArgumentException("A valid IANA timezone is required");
        }
        if (timezone.length() > 64) {
            throw new IllegalArgumentException("Timezone must not exceed 64 characters");
        }
        try {
            ZoneId.of(timezone);
        } catch (DateTimeException exception) {
            throw new IllegalArgumentException("A valid IANA timezone is required", exception);
        }

        GreetingOccasion occasion = GreetingOccasion.builder()
                .organisation(context.organisation())
                .systemCatalog(catalog)
                .occasionKey(occasionKey)
                .occasionName(occasionName)
                .description(catalog == null ? command.description() : catalog.getDescription())
                .enabled(false)
                .recurrenceType(recurrenceType)
                .fixedDate(fixedDate)
                .annualMonth(annualMonth)
                .annualDay(annualDay)
                .timezone(timezone)
                .createdBy(context.user())
                .updatedBy(context.user())
                .build();

        return occasionRepository.save(occasion);
    }

    @Transactional
    public GreetingOccasion update(UserPrincipal principal, Long occasionId,
            com.sellspark.SellsHRMS.dto.greetings.GreetingOccasionUpdateRequest request) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        if (request == null) {
            throw new IllegalArgumentException("Occasion details are required");
        }
        GreetingOccasion occasion = occasionRepository
                .findByIdAndOrganisation_Id(occasionId, context.organisation().getId())
                .orElseThrow(() -> new GreetingNotFoundException("Greeting occasion not found"));
        if (occasion.getSystemCatalog() != null
                && (request.occasionName() != null
                        && !request.occasionName().equals(occasion.getOccasionName())
                        || request.description() != null
                                && !request.description().equals(occasion.getDescription()))) {
            throw new IllegalArgumentException("System-provided occasion details cannot be edited");
        }

        if (request.occasionName() != null) {
            occasion.setOccasionName(requireText(request.occasionName(), "Occasion name is required"));
        }
        if (request.description() != null) {
            occasion.setDescription(request.description().isBlank() ? null : request.description().trim());
        }
        validateSchedule(request.recurrenceType(), request.fixedDate(), request.annualMonth(), request.annualDay());

        String timezone = request.timezone() == null || request.timezone().isBlank()
                ? occasion.getTimezone()
                : request.timezone().trim();
        if (timezone.length() > 64) {
            throw new IllegalArgumentException("Timezone must not exceed 64 characters");
        }
        try {
            ZoneId.of(timezone);
        } catch (DateTimeException exception) {
            throw new IllegalArgumentException("A valid IANA timezone is required", exception);
        }

        if (Boolean.TRUE.equals(request.enabled()) && !Boolean.TRUE.equals(occasion.getEnabled())) {
            requireActiveSmtpConfiguration(context.organisation().getId());
        }
        occasion.setRecurrenceType(request.recurrenceType());
        occasion.setFixedDate(request.fixedDate());
        occasion.setAnnualMonth(request.annualMonth());
        occasion.setAnnualDay(request.annualDay());
        occasion.setTimezone(timezone);
        if (request.enabled() != null) {
            occasion.setEnabled(request.enabled());
        }
        occasion.setUpdatedBy(context.user());
        GreetingOccasion saved = occasionRepository.save(occasion);
        employeeGreetingOccasionService.syncOccasion(context.organisation().getId(), saved.getOccasionKey());
        return saved;
    }

    private void requireActiveSmtpConfiguration(Long organisationId) {
        if (!hasActiveSmtpConfiguration(organisationId)) {
            throw new IllegalArgumentException(
                    "Configure and activate organisation SMTP before enabling greetings");
        }
    }

    private boolean hasActiveSmtpConfiguration(Long organisationId) {
        return emailConfigRepository.findByOrgIdAndIsActiveTrue(organisationId)
                .filter(config -> config.getSmtpHost() != null && !config.getSmtpHost().isBlank()
                        && config.getSmtpPort() != null
                        && config.getSmtpUsername() != null && !config.getSmtpUsername().isBlank()
                        && config.getSmtpPassword() != null && !config.getSmtpPassword().isBlank()
                        && config.getFromEmail() != null && !config.getFromEmail().isBlank())
                .isPresent();
    }

    private static String normalizeKey(String key) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("Occasion key is required");
        }
        String normalized = key.trim().toUpperCase(Locale.ROOT);
        if (!OCCASION_KEY_PATTERN.matcher(normalized).matches()) {
            throw new IllegalArgumentException("Occasion key must contain 2-64 letters, digits, underscores, or hyphens");
        }
        return normalized;
    }

    private static String requireText(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        String normalized = value.trim();
        if (normalized.length() > 120) {
            throw new IllegalArgumentException("Occasion name must not exceed 120 characters");
        }
        return normalized;
    }

    private static void validateSchedule(GreetingRecurrenceType recurrenceType,
            LocalDate fixedDate, Integer annualMonth, Integer annualDay) {
        if (recurrenceType == null) {
            throw new IllegalArgumentException("Recurrence type is required");
        }

        switch (recurrenceType) {
            case FIXED_DATE -> {
                if (fixedDate == null || annualMonth != null || annualDay != null) {
                    throw new IllegalArgumentException("Fixed-date occasions require only a fixed date");
                }
            }
            case ANNUAL_DATE -> {
                if (fixedDate != null || annualMonth == null || annualDay == null) {
                    throw new IllegalArgumentException("Annual occasions require a month and day only");
                }
                try {
                    MonthDay.of(annualMonth, annualDay);
                } catch (DateTimeException exception) {
                    throw new IllegalArgumentException("Annual occasion month and day are invalid", exception);
                }
            }
            case VARIABLE_ANNUAL_DATE -> {
                if (fixedDate != null || annualMonth != null || annualDay != null) {
                    throw new IllegalArgumentException(
                            "Variable annual occasions take their date from each scheduled occurrence");
                }
            }
        }
    }
}
