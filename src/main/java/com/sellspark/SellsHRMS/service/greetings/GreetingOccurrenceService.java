package com.sellspark.SellsHRMS.service.greetings;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.MonthDay;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccurrence;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccasion;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccurrenceStatus;
import com.sellspark.SellsHRMS.entity.greetings.GreetingDeliveryStatus;
import com.sellspark.SellsHRMS.entity.greetings.GreetingRecurrenceType;
import com.sellspark.SellsHRMS.exception.greetings.GreetingScheduleConflictException;
import com.sellspark.SellsHRMS.repository.greetings.GreetingDeliveryRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingOccasionRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingOccurrenceRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class GreetingOccurrenceService {

    private final GreetingOrganisationContextService contextService;
    private final GreetingOccasionRepository occasionRepository;
    private final GreetingOccurrenceRepository occurrenceRepository;
    private final GreetingDeliveryRepository deliveryRepository;

    @Transactional(readOnly = true)
    public List<GreetingOccurrence> getOccurrences(UserPrincipal principal) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        return occurrenceRepository.findAllOrgWideByOrganisation_IdOrderByScheduledAtUtcAsc(
                context.organisation().getId());
    }

    @Transactional
    public GreetingOccurrence schedule(UserPrincipal principal, Long occasionId,
            LocalDateTime scheduledLocalDateTime) {
        return schedule(principal, occasionId, scheduledLocalDateTime, null);
    }

    @Transactional
    public GreetingOccurrence schedule(UserPrincipal principal, Long occasionId,
            LocalDateTime scheduledLocalDateTime, String timezone) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        if (scheduledLocalDateTime == null) {
            throw new IllegalArgumentException("Scheduled local date and time are required");
        }

        GreetingOccasion occasion = occasionRepository
                .findByIdAndOrganisation_Id(occasionId, context.organisation().getId())
                .orElseThrow(() -> new IllegalArgumentException("Occasion not found for this organisation"));
        if (!Boolean.TRUE.equals(occasion.getEnabled())) {
            throw new IllegalArgumentException("Disabled occasions cannot be scheduled");
        }

        LocalDate scheduledDate = scheduledLocalDateTime.toLocalDate();
        int occurrenceYear = scheduledDate.getYear();
        validateDate(occasion, scheduledDate);
        String resolvedTimezone = timezone == null || timezone.isBlank()
                ? occasion.getTimezone()
                : timezone.trim();
        if (resolvedTimezone.length() > 64) {
            throw new IllegalArgumentException("Timezone must not exceed 64 characters");
        }

        java.util.Optional<GreetingOccurrence> existing = occurrenceRepository
                .findForUpdateByOrganisationOccasionAndYear(
                        context.organisation().getId(), occasionId, occurrenceYear);
        if (existing.isPresent()) {
            return updateExisting(context, occasion, existing.get(), scheduledLocalDateTime, resolvedTimezone);
        }

        try {
            ZoneId zone = ZoneId.of(resolvedTimezone);
            List<ZoneOffset> offsets = zone.getRules().getValidOffsets(scheduledLocalDateTime);
            if (offsets.size() != 1) {
                throw new IllegalArgumentException("Scheduled local time is ambiguous or invalid in its timezone");
            }
            LocalDateTime scheduledAtUtc = scheduledLocalDateTime
                    .atOffset(offsets.get(0))
                    .withOffsetSameInstant(ZoneOffset.UTC)
                    .toLocalDateTime();

            return occurrenceRepository.save(GreetingOccurrence.builder()
                    .organisation(context.organisation())
                    .occasion(occasion)
                    .occurrenceYear(occurrenceYear)
                    .scheduledLocalDateTime(scheduledLocalDateTime)
                    .timezone(zone.getId())
                    .scheduledAtUtc(scheduledAtUtc)
                    .build());
        } catch (DateTimeException exception) {
            throw new IllegalArgumentException("Occasion timezone is invalid", exception);
        }
    }

    @Transactional(readOnly = true)
    public GreetingOccurrence getExisting(UserPrincipal principal, Long occasionId, int occurrenceYear) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        GreetingOccasion occasion = occasionRepository
                .findByIdAndOrganisation_Id(occasionId, context.organisation().getId())
                .orElseThrow(() -> new IllegalArgumentException("Occasion not found for this organisation"));
        return occurrenceRepository.findByOrganisation_IdAndOccasion_IdAndOccurrenceYear(
                        context.organisation().getId(), occasion.getId(), occurrenceYear)
                .orElseThrow(() -> new IllegalArgumentException("No planned greeting exists for this year"));
    }

    private GreetingOccurrence updateExisting(
            GreetingAdministratorContext context,
            GreetingOccasion occasion,
            GreetingOccurrence occurrence,
            LocalDateTime scheduledLocalDateTime,
            String resolvedTimezone) {
        if (occurrence.getStatus() != GreetingOccurrenceStatus.PENDING) {
            throw new GreetingScheduleConflictException(
                    "This greeting cannot be rescheduled because it is no longer in pending state");
        }
        boolean irreversibleDelivery = deliveryRepository
                .findAllByOrganisation_IdAndOccurrence_Id(
                        context.organisation().getId(), occurrence.getId())
                .stream()
                .anyMatch(delivery -> delivery.getStatus() == GreetingDeliveryStatus.PROCESSING
                        || delivery.getStatus() == GreetingDeliveryStatus.SENT
                        || delivery.getStatus() == GreetingDeliveryStatus.RETRYING
                        || delivery.getStatus() == GreetingDeliveryStatus.UNKNOWN);
        if (irreversibleDelivery) {
            throw new GreetingScheduleConflictException(
                    "This greeting cannot be rescheduled because delivery history has progressed");
        }

        try {
            ZoneId zone = ZoneId.of(resolvedTimezone);
            validateDate(occasion, scheduledLocalDateTime.toLocalDate());
            List<ZoneOffset> offsets = zone.getRules().getValidOffsets(scheduledLocalDateTime);
            if (offsets.size() != 1) {
                throw new IllegalArgumentException("Scheduled local time is ambiguous or invalid in its timezone");
            }
            LocalDateTime utc = scheduledLocalDateTime
                    .atOffset(offsets.get(0))
                    .withOffsetSameInstant(ZoneOffset.UTC)
                    .toLocalDateTime();
            occurrence.setScheduledLocalDateTime(scheduledLocalDateTime);
            occurrence.setTimezone(zone.getId());
            occurrence.setScheduledAtUtc(utc);
            return occurrenceRepository.save(occurrence);
        } catch (DateTimeException exception) {
            throw new IllegalArgumentException("Occasion timezone or local date is invalid", exception);
        }
    }

    private static void validateDate(GreetingOccasion occasion, LocalDate scheduledDate) {
        if (occasion.getRecurrenceType() == GreetingRecurrenceType.FIXED_DATE) {
            if (!scheduledDate.equals(occasion.getFixedDate())) {
                throw new IllegalArgumentException("Scheduled date does not match the fixed occasion date");
            }
            return;
        }

        if (occasion.getRecurrenceType() == GreetingRecurrenceType.ANNUAL_DATE
                && !MonthDay.from(scheduledDate).equals(
                        MonthDay.of(occasion.getAnnualMonth(), occasion.getAnnualDay()))) {
            throw new IllegalArgumentException("Scheduled date does not match the annual occasion date");
        }
    }
}
